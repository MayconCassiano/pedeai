package com.hamburgueria.service;

import com.hamburgueria.domain.FulfillmentType;
import com.hamburgueria.domain.Order;
import com.hamburgueria.domain.OrderStatus;
import com.hamburgueria.domain.Store;
import com.hamburgueria.repository.OrderRepository;
import com.hamburgueria.web.ApiException;
import jakarta.persistence.criteria.Predicate;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderQueryService {

    private final OrderRepository orderRepository;

    public OrderQueryService(OrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    @Transactional(readOnly = true)
    public List<Order> search(
            String fromRaw, String toRaw, String statusRaw, String fulfillmentRaw, Boolean paymentPaid) {
        return search(null, fromRaw, toRaw, statusRaw, fulfillmentRaw, paymentPaid);
    }

    @Transactional(readOnly = true)
    public List<Order> search(
            Store store,
            String fromRaw,
            String toRaw,
            String statusRaw,
            String fulfillmentRaw,
            Boolean paymentPaid) {
        LocalDate from = optionalDate(fromRaw, "Data inicial inválida");
        LocalDate to = optionalDate(toRaw, "Data final inválida");
        if (from != null && to != null && from.isAfter(to)) {
            throw new ApiException(400, "A data inicial não pode ser posterior à data final");
        }
        OrderStatus status = optionalStatus(statusRaw);
        FulfillmentType fulfillment = optionalFulfillment(fulfillmentRaw);
        return orderRepository.findAll(
                (root, query, cb) -> {
                    List<Predicate> predicates = new ArrayList<>();
                    if (store == null) {
                        predicates.add(cb.isTrue(root.get("store").get("legacy")));
                    } else {
                        predicates.add(cb.equal(root.get("store").get("id"), store.getId()));
                    }
                    if (from != null) {
                        predicates.add(cb.greaterThanOrEqualTo(root.get("orderDate"), from));
                    }
                    if (to != null) {
                        predicates.add(cb.lessThanOrEqualTo(root.get("orderDate"), to));
                    }
                    if (status != null) {
                        predicates.add(cb.equal(root.get("status"), status));
                    }
                    if (fulfillment != null) {
                        predicates.add(cb.equal(root.get("fulfillmentType"), fulfillment));
                    }
                    if (paymentPaid != null) {
                        predicates.add(cb.equal(root.get("paymentPaid"), paymentPaid));
                    }
                    return cb.and(predicates.toArray(Predicate[]::new));
                },
                Sort.by(Sort.Direction.DESC, "createdAt"));
    }

    private static LocalDate optionalDate(String raw, String message) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(raw.trim());
        } catch (DateTimeParseException ex) {
            throw new ApiException(400, message);
        }
    }

    private static OrderStatus optionalStatus(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return OrderStatus.valueOf(raw.trim());
        } catch (IllegalArgumentException ex) {
            throw new ApiException(400, "Status inválido");
        }
    }

    private static FulfillmentType optionalFulfillment(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return FulfillmentType.valueOf(raw.trim());
        } catch (IllegalArgumentException ex) {
            throw new ApiException(400, "Tipo de atendimento inválido");
        }
    }
}
