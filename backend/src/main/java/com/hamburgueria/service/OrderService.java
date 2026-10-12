package com.hamburgueria.service;

import com.hamburgueria.domain.Extra;
import com.hamburgueria.domain.FulfillmentType;
import com.hamburgueria.domain.Order;
import com.hamburgueria.domain.OrderDailySequence;
import com.hamburgueria.domain.OrderIdempotencyKey;
import com.hamburgueria.domain.OrderItem;
import com.hamburgueria.domain.OrderItemExtra;
import com.hamburgueria.domain.OrderStatus;
import com.hamburgueria.domain.Product;
import com.hamburgueria.domain.Store;
import com.hamburgueria.domain.StoreSettings;
import com.hamburgueria.domain.StoreStatus;
import com.hamburgueria.repository.ExtraRepository;
import com.hamburgueria.repository.NativeLockRepository;
import com.hamburgueria.repository.OrderDailySequenceRepository;
import com.hamburgueria.repository.OrderIdempotencyRepository;
import com.hamburgueria.repository.OrderRepository;
import com.hamburgueria.repository.ProductRepository;
import com.hamburgueria.repository.StoreSettingsRepository;
import com.hamburgueria.web.ApiException;
import com.hamburgueria.web.dto.PublicCreateOrderRequest;
import com.hamburgueria.web.dto.PublicOrderPreviewRequest;
import com.hamburgueria.web.dto.PublicOrderPreviewResponse;
import com.hamburgueria.web.dto.PublicOrderResponse;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {

    private static final int MAX_IDEMPOTENCY_ATTEMPTS = 5;
    private static final int MAX_EXTRA_QTY = 20;

    /**
     * Allowed status flow. Fulfillment-specific restrictions (SAIU_ENTREGA only for
     * delivery, PRONTO -> CONCLUIDO only for pickup) are applied on top of this map.
     */
    private static final Map<OrderStatus, Set<OrderStatus>> ALLOWED_TRANSITIONS = Map.of(
            OrderStatus.RECEBIDO, EnumSet.of(OrderStatus.EM_PREPARO, OrderStatus.CANCELADO),
            OrderStatus.EM_PREPARO, EnumSet.of(OrderStatus.PRONTO, OrderStatus.CANCELADO),
            OrderStatus.PRONTO,
            EnumSet.of(OrderStatus.SAIU_ENTREGA, OrderStatus.CONCLUIDO, OrderStatus.CANCELADO),
            OrderStatus.SAIU_ENTREGA, EnumSet.of(OrderStatus.CONCLUIDO, OrderStatus.CANCELADO),
            OrderStatus.CONCLUIDO, EnumSet.noneOf(OrderStatus.class),
            OrderStatus.CANCELADO, EnumSet.noneOf(OrderStatus.class));

    private final NativeLockRepository nativeLockRepository;
    private final OrderIdempotencyRepository orderIdempotencyRepository;
    private final OrderRepository orderRepository;
    private final StoreSettingsRepository storeSettingsRepository;
    private final ProductRepository productRepository;
    private final ExtraRepository extraRepository;
    private final CatalogAdminService catalogAdminService;
    private final DiscountService discountService;
    private final OrderDailySequenceRepository orderDailySequenceRepository;
    private final StoreContext storeContext;
    private final Clock clock;
    private final ZoneId zoneId;

    public OrderService(
            NativeLockRepository nativeLockRepository,
            OrderIdempotencyRepository orderIdempotencyRepository,
            OrderRepository orderRepository,
            StoreSettingsRepository storeSettingsRepository,
            ProductRepository productRepository,
            ExtraRepository extraRepository,
            CatalogAdminService catalogAdminService,
            DiscountService discountService,
            OrderDailySequenceRepository orderDailySequenceRepository,
            StoreContext storeContext,
            Clock clock,
            ZoneId zoneId) {
        this.nativeLockRepository = nativeLockRepository;
        this.orderIdempotencyRepository = orderIdempotencyRepository;
        this.orderRepository = orderRepository;
        this.storeSettingsRepository = storeSettingsRepository;
        this.productRepository = productRepository;
        this.extraRepository = extraRepository;
        this.catalogAdminService = catalogAdminService;
        this.discountService = discountService;
        this.orderDailySequenceRepository = orderDailySequenceRepository;
        this.storeContext = storeContext;
        this.clock = clock;
        this.zoneId = zoneId;
    }

    @Transactional
    public PublicOrderResponse createFromPublicRequest(String rawKey, PublicCreateOrderRequest request) {
        return createForStore(storeContext.requireLegacyStore(), rawKey, request);
    }

    @Transactional
    public PublicOrderResponse createForStore(Store store, String rawKey, PublicCreateOrderRequest request) {
        if (store == null || store.getId() == null) {
            throw new ApiException(500, "Loja não configurada");
        }
        if (store.getStatus() != StoreStatus.ACTIVE) {
            throw new ApiException(409, "Loja indisponível");
        }
        String key = IdempotencyKeyValidator.validate(rawKey);
        request.setCustomerPhone(WhatsAppE164.requireCustomerPhone(request.getCustomerPhone()));
        for (int attempt = 0; attempt < MAX_IDEMPOTENCY_ATTEMPTS; attempt++) {
            if (nativeLockRepository.insertIdempotencyKey(store.getId(), key)) {
                return createOwned(store, key, request);
            }
            OrderIdempotencyKey existing = orderIdempotencyRepository
                    .lockShareByStoreAndKey(store.getId(), key)
                    .orElse(null);
            if (existing == null) {
                continue;
            }
            if (existing.getOrder() != null) {
                if (existing.getOrder().getStore() == null
                        || !store.getId().equals(existing.getOrder().getStore().getId())) {
                    throw new ApiException(500, "Idempotency-Key inconsistente");
                }
                Long orderId = existing.getOrder().getId();
                Order order = orderRepository.findByIdWithItems(orderId)
                        .orElseThrow(() -> new ApiException(500, "Pedido de replay não encontrado"));
                order.getItems().forEach(item -> item.getExtras().size());
                return PublicOrderResponse.from(order);
            }
            throw new ApiException(500, "Idempotency-Key inconsistente");
        }
        throw new ApiException(503, "Não foi possível processar a chave de idempotência. Tente novamente.");
    }

    private PublicOrderResponse createOwned(Store store, String key, PublicCreateOrderRequest request) {
        if (request.getItems() == null || request.getItems().isEmpty()) {
            throw new ApiException(400, "Pedido sem itens");
        }
        Map<Long, Integer> qtyByProduct = new TreeMap<>();
        Set<Long> extraIds = new TreeSet<>();
        for (PublicCreateOrderRequest.Item item : request.getItems()) {
            if (item.getProductId() == null || item.getQuantity() < 1) {
                throw new ApiException(400, "Item inválido");
            }
            qtyByProduct.merge(item.getProductId(), item.getQuantity(), Integer::sum);
            if (item.getExtras() == null) {
                continue;
            }
            for (PublicCreateOrderRequest.ExtraQty extra : item.getExtras()) {
                if (extra.getExtraId() == null || extra.getQuantity() < 1 || extra.getQuantity() > MAX_EXTRA_QTY) {
                    throw new ApiException(400, "Adicional inválido");
                }
                extraIds.add(extra.getExtraId());
            }
        }

        StoreSettings settings = storeSettingsRepository.lockByStoreId(store.getId())
                .orElseThrow(() -> new ApiException(500, "Loja não configurada"));
        if (!settings.isOpen()) {
            throw new ApiException(409, StoreSettingsService.CLOSED_MESSAGE);
        }

        Map<Long, Product> products = new HashMap<>();
        for (Long productId : qtyByProduct.keySet()) {
            Product product = productRepository.lockByIdAndStoreId(productId, store.getId())
                    .orElseThrow(() -> new ApiException(400, "Produto não encontrado"));
            products.put(productId, product);
        }

        Map<Long, Extra> extras = new HashMap<>();
        for (Long extraId : extraIds) {
            Extra extra = extraRepository.lockByIdAndStoreId(extraId, store.getId())
                    .orElseThrow(() -> new ApiException(400, "Adicional inválido"));
            extras.put(extraId, extra);
        }

        if (request.getFulfillmentType() == FulfillmentType.DELIVERY && !settings.isDeliveryEnabled()) {
            throw new ApiException(400, "Entrega não está disponível");
        }
        if (request.getFulfillmentType() == FulfillmentType.PICKUP && !settings.isPickupEnabled()) {
            throw new ApiException(400, "Retirada não está disponível");
        }
        if (request.getFulfillmentType() == FulfillmentType.DELIVERY) {
            PublicCreateOrderRequest.Address address = request.getAddress();
            if (address == null
                    || isBlank(address.getStreet())
                    || isBlank(address.getNumber())
                    || isBlank(address.getNeighborhood())
                    || isBlank(address.getCity())) {
                throw new ApiException(400, "Endereço obrigatório para entrega");
            }
        }

        for (PublicCreateOrderRequest.Item item : request.getItems()) {
            if (item.getExtras() == null) {
                continue;
            }
            Product product = products.get(item.getProductId());
            for (PublicCreateOrderRequest.ExtraQty extraQty : item.getExtras()) {
                Extra extra = extras.get(extraQty.getExtraId());
                if (!catalogAdminService.isExtraAllowed(product, extra)) {
                    throw new ApiException(400, "Adicional inválido");
                }
            }
        }

        List<String> unavailable = collectUnavailableProducts(request.getItems(), products);
        if (!unavailable.isEmpty()) {
            throw ApiException.stockShortages(List.copyOf(unavailable));
        }

        BigDecimal subtotal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        for (PublicCreateOrderRequest.Item item : request.getItems()) {
            Product product = products.get(item.getProductId());
            subtotal = subtotal.add(product.getPrice().multiply(BigDecimal.valueOf(item.getQuantity())));
            if (item.getExtras() == null) {
                continue;
            }
            for (PublicCreateOrderRequest.ExtraQty extraQty : item.getExtras()) {
                Extra extra = extras.get(extraQty.getExtraId());
                subtotal = subtotal.add(extra.getPrice().multiply(BigDecimal.valueOf(extraQty.getQuantity())));
            }
        }
        subtotal = subtotal.setScale(2, RoundingMode.HALF_UP);

        BigDecimal min = settings.getMinOrderAmount();
        if (min != null && min.compareTo(BigDecimal.ZERO) > 0 && subtotal.compareTo(min) < 0) {
            throw new ApiException(400, "Pedido abaixo do mínimo");
        }

        BigDecimal fee = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        if (request.getFulfillmentType() == FulfillmentType.DELIVERY) {
            fee = settings.getDeliveryFee().setScale(2, RoundingMode.HALF_UP);
        }
        LocalDate today = LocalDate.now(clock.withZone(zoneId));
        DiscountCalculator.AppliedDiscount applied =
                discountService.quote(request.getItems(), products, extras, today);
        BigDecimal discount = applied.amount().setScale(2, RoundingMode.HALF_UP);
        if (discount.compareTo(BigDecimal.ZERO) < 0 || discount.compareTo(subtotal) > 0) {
            throw new ApiException(500, "Desconto inválido");
        }
        BigDecimal total = subtotal.subtract(discount).add(fee).setScale(2, RoundingMode.HALF_UP);
        nativeLockRepository.ensureDailySequenceRow(store.getId(), today);
        OrderDailySequence sequence = orderDailySequenceRepository.lockByStoreAndDate(store.getId(), today)
                .orElseThrow(() -> new ApiException(500, "Sequência diária indisponível"));
        if (sequence.getLastNumber() >= 9999) {
            throw new ApiException(400, "Limite diário de pedidos atingido");
        }
        sequence.setLastNumber(sequence.getLastNumber() + 1);
        String publicCode = String.format("%04d", sequence.getLastNumber());

        Order order = new Order();
        order.setStore(store);
        order.setPublicCode(publicCode);
        order.setOrderDate(today);
        order.setStatus(OrderStatus.RECEBIDO);
        order.setFulfillmentType(request.getFulfillmentType());
        order.setCustomerName(request.getCustomerName());
        order.setCustomerPhone(request.getCustomerPhone());
        order.setPaymentMethod(request.getPaymentMethod());
        order.setSubtotal(subtotal);
        order.setDiscountName(applied.applied() ? applied.name() : null);
        order.setDiscountAmount(discount);
        order.setDeliveryFee(fee);
        order.setTotal(total);
        if (request.getFulfillmentType() == FulfillmentType.DELIVERY && request.getAddress() != null) {
            order.setAddressStreet(request.getAddress().getStreet());
            order.setAddressNumber(request.getAddress().getNumber());
            order.setAddressComplement(request.getAddress().getComplement());
            order.setAddressNeighborhood(request.getAddress().getNeighborhood());
            order.setAddressCity(request.getAddress().getCity());
        }

        for (PublicCreateOrderRequest.Item reqItem : request.getItems()) {
            Product product = products.get(reqItem.getProductId());
            OrderItem item = new OrderItem();
            item.setStore(store);
            item.setProduct(product);
            item.setProductName(WhatsAppMessageBuilder.visibleText(product.getName()));
            item.setUnitPrice(product.getPrice());
            item.setQuantity(reqItem.getQuantity());
            item.setNotes(reqItem.getNotes());
            if (reqItem.getExtras() != null) {
                for (PublicCreateOrderRequest.ExtraQty extraQty : reqItem.getExtras()) {
                    Extra extra = extras.get(extraQty.getExtraId());
                    OrderItemExtra line = new OrderItemExtra();
                    line.setExtraName(WhatsAppMessageBuilder.visibleText(extra.getName()));
                    line.setUnitPrice(extra.getPrice());
                    line.setQuantity(extraQty.getQuantity());
                    item.addExtra(line);
                }
            }
            order.addItem(item);
        }

        order.setWhatsappMessage("");
        order.setWhatsappUrl("");
        orderRepository.saveAndFlush(order);

        OrderIdempotencyKey keyEntity = orderIdempotencyRepository
                .findByStoreIdAndIdempotencyKey(store.getId(), key)
                .orElseThrow(() -> new ApiException(500, "Chave de idempotência não encontrada"));
        keyEntity.setOrder(order);
        orderIdempotencyRepository.save(keyEntity);

        String message = WhatsAppMessageBuilder.buildMessage(order, settings.getName(), zoneId);
        String url = WhatsAppMessageBuilder.buildUrl(settings.getWhatsappE164(), message);
        order.setWhatsappMessage(message);
        order.setWhatsappUrl(url);
        orderRepository.save(order);

        return PublicOrderResponse.from(order);
    }

    @Transactional(readOnly = true)
    public PublicOrderPreviewResponse preview(PublicOrderPreviewRequest request) {
        return preview(storeContext.requireLegacyStore(), request);
    }

    @Transactional(readOnly = true)
    public PublicOrderPreviewResponse preview(Store store, PublicOrderPreviewRequest request) {
        if (request.getItems() == null || request.getItems().isEmpty()) {
            throw new ApiException(400, "Pedido sem itens");
        }
        Map<Long, Integer> qtyByProduct = new TreeMap<>();
        Set<Long> extraIds = new TreeSet<>();
        for (PublicCreateOrderRequest.Item item : request.getItems()) {
            if (item.getProductId() == null || item.getQuantity() < 1) {
                throw new ApiException(400, "Item inválido");
            }
            qtyByProduct.merge(item.getProductId(), item.getQuantity(), Integer::sum);
            if (item.getExtras() == null) {
                continue;
            }
            for (PublicCreateOrderRequest.ExtraQty extra : item.getExtras()) {
                if (extra.getExtraId() == null || extra.getQuantity() < 1 || extra.getQuantity() > MAX_EXTRA_QTY) {
                    throw new ApiException(400, "Adicional inválido");
                }
                extraIds.add(extra.getExtraId());
            }
        }

        if (store == null || store.getId() == null) {
            throw new ApiException(500, "Loja não configurada");
        }
        StoreSettings settings = storeSettingsRepository.findByStore_Id(store.getId())
                .orElseThrow(() -> new ApiException(500, "Loja não configurada"));

        Map<Long, Product> products = new HashMap<>();
        for (Long productId : qtyByProduct.keySet()) {
            Product product = productRepository.findByIdAndStore_Id(productId, store.getId())
                    .orElseThrow(() -> new ApiException(400, "Produto não encontrado"));
            products.put(productId, product);
        }

        Map<Long, Extra> extras = new HashMap<>();
        for (Long extraId : extraIds) {
            Extra extra = extraRepository.findByIdAndStore_Id(extraId, store.getId())
                    .orElseThrow(() -> new ApiException(400, "Adicional inválido"));
            extras.put(extraId, extra);
        }

        for (PublicCreateOrderRequest.Item item : request.getItems()) {
            if (item.getExtras() == null) {
                continue;
            }
            Product product = products.get(item.getProductId());
            for (PublicCreateOrderRequest.ExtraQty extraQty : item.getExtras()) {
                Extra extra = extras.get(extraQty.getExtraId());
                if (!catalogAdminService.isExtraAllowed(product, extra)) {
                    throw new ApiException(400, "Adicional inválido");
                }
            }
        }

        BigDecimal subtotal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        for (PublicCreateOrderRequest.Item item : request.getItems()) {
            Product product = products.get(item.getProductId());
            subtotal = subtotal.add(product.getPrice().multiply(BigDecimal.valueOf(item.getQuantity())));
            if (item.getExtras() == null) {
                continue;
            }
            for (PublicCreateOrderRequest.ExtraQty extraQty : item.getExtras()) {
                Extra extra = extras.get(extraQty.getExtraId());
                subtotal = subtotal.add(extra.getPrice().multiply(BigDecimal.valueOf(extraQty.getQuantity())));
            }
        }
        subtotal = subtotal.setScale(2, RoundingMode.HALF_UP);

        BigDecimal fee = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        if (request.getFulfillmentType() == FulfillmentType.DELIVERY && settings.isDeliveryEnabled()) {
            fee = settings.getDeliveryFee().setScale(2, RoundingMode.HALF_UP);
        }
        LocalDate today = LocalDate.now(clock.withZone(zoneId));
        DiscountCalculator.AppliedDiscount applied =
                discountService.quote(request.getItems(), products, extras, today);
        BigDecimal discount = applied.amount().setScale(2, RoundingMode.HALF_UP);
        if (discount.compareTo(BigDecimal.ZERO) < 0 || discount.compareTo(subtotal) > 0) {
            discount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            applied = DiscountCalculator.AppliedDiscount.none();
        }
        BigDecimal total = subtotal.subtract(discount).add(fee).setScale(2, RoundingMode.HALF_UP);
        return new PublicOrderPreviewResponse(
                subtotal,
                applied.applied() ? applied.name() : null,
                discount,
                fee,
                total);
    }

    @Transactional
    public Order updateStatus(Long orderId, OrderStatus target) {
        return updateStatus(storeContext.requireLegacyStore(), orderId, target);
    }

    @Transactional
    public Order updateStatus(Store store, Long orderId, OrderStatus target) {
        Order order = requireStoreOrder(store, orderRepository.lockById(orderId)
                .orElseThrow(() -> new ApiException(404, "Pedido não encontrado")));
        // Force-load items/product while holding the order row lock.
        order.getItems().forEach(item -> {
            if (item.getProduct() != null) {
                item.getProduct().getId();
            }
        });
        validateTransition(order, target);
        if (target == OrderStatus.CANCELADO) {
            cancelLocked(order);
            Order loaded = orderRepository.findByIdWithItems(order.getId()).orElse(order);
            loaded.getItems().forEach(item -> item.getExtras().size());
            return loaded;
        }
        order.setStatus(target);
        Order loaded = orderRepository.findByIdWithItems(order.getId()).orElse(order);
        loaded.getItems().forEach(item -> item.getExtras().size());
        return loaded;
    }

    private void validateTransition(Order order, OrderStatus target) {
        OrderStatus current = order.getStatus();
        if (current == target) {
            return;
        }
        if (!ALLOWED_TRANSITIONS.get(current).contains(target)) {
            throw new ApiException(400, "Transição de status inválida: " + current + " -> " + target);
        }
        boolean delivery = order.getFulfillmentType() == FulfillmentType.DELIVERY;
        if (target == OrderStatus.SAIU_ENTREGA && !delivery) {
            throw new ApiException(400, "SAIU_ENTREGA somente para entrega");
        }
        if (target == OrderStatus.CONCLUIDO && current == OrderStatus.PRONTO && delivery) {
            throw new ApiException(400, "Pedido de entrega deve passar por SAIU_ENTREGA antes de CONCLUIDO");
        }
    }

    private void cancelLocked(Order order) {
        if (order.getStatus() == OrderStatus.CANCELADO) {
            return;
        }
        order.setStatus(OrderStatus.CANCELADO);
    }

    @Transactional
    public Order updatePaymentPaid(Long orderId, boolean paid) {
        return updatePaymentPaid(storeContext.requireLegacyStore(), orderId, paid);
    }

    @Transactional
    public Order updatePaymentPaid(Store store, Long orderId, boolean paid) {
        Order order = requireStoreOrder(store, orderRepository.lockById(orderId)
                .orElseThrow(() -> new ApiException(404, "Pedido não encontrado")));
        order.setPaymentPaid(paid);
        Order loaded = orderRepository.findByIdWithItems(order.getId()).orElse(order);
        loaded.getItems().forEach(item -> item.getExtras().size());
        return loaded;
    }

    @Transactional(readOnly = true)
    public Order getByPublicCodeAndDate(LocalDate orderDate, String code) {
        return getByPublicCodeAndDate(storeContext.requireLegacyStore(), orderDate, code);
    }

    @Transactional(readOnly = true)
    public Order getByPublicCodeAndDate(Store store, LocalDate orderDate, String code) {
        if (orderDate == null) {
            throw new ApiException(400, "Data do pedido inválida");
        }
        if (code == null || !code.matches("\\d{4}")) {
            throw new ApiException(400, "Código do pedido inválido");
        }
        if (store == null || store.getId() == null) {
            throw new ApiException(500, "Loja não configurada");
        }
        Order ref = orderRepository.findByStore_IdAndPublicCodeAndOrderDate(store.getId(), code, orderDate)
                .orElseThrow(() -> new ApiException(404, "Pedido não encontrado"));
        Order order = orderRepository.findByIdWithItems(ref.getId())
                .orElseThrow(() -> new ApiException(404, "Pedido não encontrado"));
        order.getItems().forEach(item -> item.getExtras().size());
        return order;
    }

    public static LocalDate parseOrderDate(String rawDate) {
        if (rawDate == null || rawDate.isBlank()) {
            throw new ApiException(400, "Data do pedido inválida");
        }
        try {
            return LocalDate.parse(rawDate);
        } catch (DateTimeParseException ex) {
            throw new ApiException(400, "Data do pedido inválida");
        }
    }

    @Transactional(readOnly = true)
    public List<Order> list() {
        return list(storeContext.requireLegacyStore());
    }

    @Transactional(readOnly = true)
    public List<Order> list(Store store) {
        return orderRepository.findByStore_IdOrderByIdAsc(store.getId());
    }

    @Transactional(readOnly = true)
    public Order getById(Long id) {
        return getById(storeContext.requireLegacyStore(), id);
    }

    @Transactional(readOnly = true)
    public Order getById(Store store, Long id) {
        Order order = requireStoreOrder(store, orderRepository.findByIdWithItems(id)
                .orElseThrow(() -> new ApiException(404, "Pedido não encontrado")));
        order.getItems().forEach(item -> item.getExtras().size());
        return order;
    }

    private static Order requireStoreOrder(Store store, Order order) {
        if (store == null
                || store.getId() == null
                || order.getStore() == null
                || !store.getId().equals(order.getStore().getId())) {
            throw new ApiException(404, "Pedido não encontrado");
        }
        return order;
    }

    /**
     * Walks every order line in appearance order and never throws inside the loop.
     * products.available is the only availability source.
     */
    private List<String> collectUnavailableProducts(
            List<PublicCreateOrderRequest.Item> items, Map<Long, Product> products) {
        Set<Long> seenProducts = new LinkedHashSet<>();
        List<String> unavailable = new ArrayList<>();
        for (PublicCreateOrderRequest.Item item : items) {
            if (!seenProducts.add(item.getProductId())) {
                continue;
            }
            Product product = products.get(item.getProductId());
            if (product != null && !product.isAvailable()) {
                unavailable.add("🍔 " + product.getName() + ": estoque esgotado.");
            }
        }
        return unavailable;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
