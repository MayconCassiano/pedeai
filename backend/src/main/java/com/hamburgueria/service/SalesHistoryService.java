package com.hamburgueria.service;

import com.hamburgueria.domain.Order;
import com.hamburgueria.domain.Store;
import com.hamburgueria.repository.OrderIdempotencyRepository;
import com.hamburgueria.repository.OrderRepository;
import com.hamburgueria.web.ApiException;
import com.hamburgueria.web.dto.SalesDtos;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SalesHistoryService {

    private final OrderRepository orderRepository;
    private final OrderIdempotencyRepository orderIdempotencyRepository;
    private final OrderReportWriter reportWriter;
    private final SalesDashboardService salesDashboardService;

    public SalesHistoryService(
            OrderRepository orderRepository,
            OrderIdempotencyRepository orderIdempotencyRepository,
            OrderReportWriter reportWriter,
            SalesDashboardService salesDashboardService) {
        this.orderRepository = orderRepository;
        this.orderIdempotencyRepository = orderIdempotencyRepository;
        this.reportWriter = reportWriter;
        this.salesDashboardService = salesDashboardService;
    }

    @Transactional(readOnly = true)
    public SalesDtos.HistoryPreview preview(DateRange period) {
        return preview(null, period);
    }

    @Transactional(readOnly = true)
    public SalesDtos.HistoryPreview preview(Store store, DateRange period) {
        return new SalesDtos.HistoryPreview(
                period.from().toString(), period.to().toString(), deletableOrders(store, period).size());
    }

    @Transactional(readOnly = true)
    public byte[] export(DateRange period) {
        return export(null, period);
    }

    @Transactional(readOnly = true)
    public byte[] export(Store store, DateRange period) {
        return writeReport(store, period, loadDeletableWithLines(store, period));
    }

    @Transactional
    public SalesDtos.HistoryDeleted clear(DateRange period, boolean confirm) {
        return clear(null, period, confirm);
    }

    @Transactional
    public SalesDtos.HistoryDeleted clear(Store store, DateRange period, boolean confirm) {
        if (!confirm) {
            throw new ApiException(400, "Confirme a exclusão do histórico");
        }
        List<Order> orders = loadDeletableWithLines(store, period);
        writeReport(store, period, orders);
        if (!orders.isEmpty()) {
            List<Long> ids = orders.stream().map(Order::getId).toList();
            orderIdempotencyRepository.deleteByOrderIds(ids);
            orderRepository.deleteAll(orders);
            orderRepository.flush();
        }
        return new SalesDtos.HistoryDeleted(orders.size());
    }

    private byte[] writeReport(Store store, DateRange period, List<Order> orders) {
        SalesDtos.SalesDashboard dashboard = store == null
                ? salesDashboardService.dashboard(period)
                : salesDashboardService.dashboard(store, period);
        try {
            return reportWriter.write(new OrderReportWriter.Report(
                    period,
                    orders,
                    dashboard.totalOrders(),
                    dashboard.receivedAmount(),
                    dashboard.averageTicket(),
                    dashboard.topProducts()));
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ApiException(500, "Não foi possível gerar o relatório XLSX. Nenhum pedido foi excluído.");
        }
    }

    private List<Order> deletableOrders(Store store, DateRange period) {
        if (store == null) {
            return orderRepository.findDeletableByPeriod(period.from(), period.to());
        }
        return orderRepository.findDeletableByStoreAndPeriod(store.getId(), period.from(), period.to());
    }

    private List<Order> loadDeletableWithLines(Store store, DateRange period) {
        List<Order> headers = deletableOrders(store, period);
        if (headers.isEmpty()) {
            return List.of();
        }
        List<Long> ids = headers.stream().map(Order::getId).toList();
        List<Order> loaded = new ArrayList<>(orderRepository.findWithLinesByIdIn(ids));
        if (store != null) {
            loaded.removeIf(order -> order.getStore() == null || !store.getId().equals(order.getStore().getId()));
        }
        loaded.sort(Comparator.comparing(Order::getOrderDate).thenComparing(Order::getPublicCode));
        loaded.forEach(order -> order.getItems().forEach(item -> item.getExtras().size()));
        return loaded;
    }
}
