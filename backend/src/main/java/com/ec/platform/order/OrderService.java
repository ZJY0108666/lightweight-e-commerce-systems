package com.ec.platform.order;

import com.ec.platform.address.Address;
import com.ec.platform.address.AddressRepository;
import com.ec.platform.cart.CartItem;
import com.ec.platform.cart.CartItemRepository;
import com.ec.platform.catalog.Shop;
import com.ec.platform.catalog.ShopRepository;
import com.ec.platform.catalog.ShopStatus;
import com.ec.platform.catalog.Sku;
import com.ec.platform.catalog.SkuRepository;
import com.ec.platform.catalog.Spu;
import com.ec.platform.catalog.SpuStatus;
import com.ec.platform.common.BusinessException;
import com.ec.platform.common.DateRanges;
import com.ec.platform.common.PageResult;
import com.ec.platform.common.SecurityUtils;
import com.ec.platform.message.MessageService;
import com.ec.platform.message.MessageType;
import com.ec.platform.menu.DailyMenuDto;
import com.ec.platform.menu.DailyMenuItemDto;
import com.ec.platform.menu.DailyMenuService;
import com.ec.platform.pickup.PickupCodeGenerator;
import com.ec.platform.pickup.PickupSlotService;
import com.ec.platform.state.OrderStateMachine;
import com.ec.platform.stock.StockChangeSource;
import com.ec.platform.stock.StockLogService;
import com.ec.platform.state.OrderStatus;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Slf4j
@Transactional
public class OrderService {

    private static final DateTimeFormatter ORDER_NO_TIME =
            DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final AddressRepository addressRepository;
    private final SkuRepository skuRepository;
    private final CartItemRepository cartItemRepository;
    private final AfterSaleRepository afterSaleRepository;
    private final MessageService messageService;
    private final StockLogService stockLogService;
    private final OrderProperties orderProperties;
    private final DailyMenuService dailyMenuService;
    private final ShopRepository shopRepository;
    private final PickupSlotService pickupSlotService;
    private final PickupCodeGenerator pickupCodeGenerator;
    private final TransactionTemplate requiresNewTx;

    public OrderService(OrderRepository orderRepository,
                        PaymentRepository paymentRepository,
                        AddressRepository addressRepository,
                        SkuRepository skuRepository,
                        CartItemRepository cartItemRepository,
                        AfterSaleRepository afterSaleRepository,
                        MessageService messageService,
                        StockLogService stockLogService,
                        OrderProperties orderProperties,
                        DailyMenuService dailyMenuService,
                        ShopRepository shopRepository,
                        PickupSlotService pickupSlotService,
                        PickupCodeGenerator pickupCodeGenerator,
                        PlatformTransactionManager transactionManager) {
        this.orderRepository = orderRepository;
        this.paymentRepository = paymentRepository;
        this.addressRepository = addressRepository;
        this.skuRepository = skuRepository;
        this.cartItemRepository = cartItemRepository;
        this.afterSaleRepository = afterSaleRepository;
        this.messageService = messageService;
        this.stockLogService = stockLogService;
        this.orderProperties = orderProperties;
        this.dailyMenuService = dailyMenuService;
        this.shopRepository = shopRepository;
        this.pickupSlotService = pickupSlotService;
        this.pickupCodeGenerator = pickupCodeGenerator;
        this.requiresNewTx = new TransactionTemplate(transactionManager);
        this.requiresNewTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public OrderDto create(CreateOrderRequest request) {
        Long userId = SecurityUtils.currentUserId();
        String clientRequestId = request.clientRequestId().trim();
        FulfillmentType fulfillmentType = parseFulfillment(request.fulfillmentType());
        String pickupSlot = request.pickupSlot() == null ? null : request.pickupSlot().trim();

        Optional<Order> existing = orderRepository.findByUserIdAndClientRequestId(userId, clientRequestId);
        if (existing.isPresent()) {
            return toDto(existing.get());
        }

        Address address = addressRepository.findByIdAndUserId(request.addressId(), userId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "收货地址不存在"));

        Map<Long, Integer> quantities = new LinkedHashMap<>();
        for (OrderItemRequest item : request.items()) {
            quantities.merge(item.skuId(), item.quantity(), Integer::sum);
        }

        List<OrderItem> orderItems = new ArrayList<>();
        long totalCents = 0;
        Long shopId = null;

        for (Map.Entry<Long, Integer> entry : quantities.entrySet()) {
            int quantity = entry.getValue();
            if (quantity > 99) {
                throw new BusinessException("单件商品最多 99 件");
            }
            Sku sku = skuRepository.findByIdAndActiveTrue(entry.getKey())
                    .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "商品规格不存在或已下架"));
            Spu spu = sku.getSpu();
            if (spu.getStatus() != SpuStatus.ON_SALE) {
                throw new BusinessException("商品已下架：" + spu.getTitle());
            }
            if (sku.getStock() < quantity) {
                throw new BusinessException("库存不足：" + spu.getTitle() + " / " + sku.getName());
            }
            if (shopId == null) {
                shopId = spu.getShop().getId();
            } else if (!shopId.equals(spu.getShop().getId())) {
                throw new BusinessException("一笔订单只能包含同一店铺的商品");
            }

            long subtotalCents = sku.getPriceCents() * quantity;
            OrderItem orderItem = new OrderItem();
            orderItem.setSpuId(spu.getId());
            orderItem.setSkuId(sku.getId());
            orderItem.setSpuTitle(spu.getTitle());
            orderItem.setSkuName(sku.getName());
            orderItem.setMainImage(spu.getMainImage());
            orderItem.setPriceCents(sku.getPriceCents());
            orderItem.setQuantity(quantity);
            orderItem.setSubtotalCents(subtotalCents);
            orderItems.add(orderItem);
            totalCents += subtotalCents;
        }

        requireActiveShop(shopId);
        dailyMenuService.assertOrderable(shopId, orderItems, LocalDateTime.now());

        LocalDate pickupDate = null;
        String pickupCode = null;
        if (fulfillmentType == FulfillmentType.PICKUP) {
            if (pickupSlot == null || pickupSlot.isBlank()) {
                throw new BusinessException("请选择自提时段");
            }
            pickupDate = LocalDate.now();
            DailyMenuDto menu = dailyMenuService.publicMenu(shopId, pickupDate);
            if (!menu.published() || menu.items().isEmpty()) {
                throw new BusinessException("当天菜单未发布，暂不支持自提");
            }
            Set<Long> menuSpuIds = new HashSet<>();
            for (DailyMenuItemDto menuItem : menu.items()) {
                menuSpuIds.add(menuItem.spuId());
            }
            int totalQuantity = 0;
            for (OrderItem orderItem : orderItems) {
                if (!menuSpuIds.contains(orderItem.getSpuId())) {
                    throw new BusinessException("「" + orderItem.getSpuTitle()
                            + "」不在当天自提菜单中");
                }
                totalQuantity += orderItem.getQuantity();
            }
            pickupSlotService.requireSlot(shopId, pickupSlot);
            pickupSlotService.ensureOrderCapacity(shopId, pickupDate, pickupSlot, totalQuantity);
            pickupCode = pickupCodeGenerator.generate(shopId, pickupDate);
        }

        Order order = new Order();
        order.setOrderNo(generateOrderNo());
        order.setUserId(userId);
        order.setShopId(shopId);
        order.setStatus(OrderStatus.PENDING_PAYMENT);
        order.setFulfillmentType(fulfillmentType);
        order.setTotalCents(totalCents);
        order.setReceiver(address.getReceiver());
        order.setPhone(address.getPhone());
        order.setAddressLine(address.getAddressLine());
        order.setClientRequestId(clientRequestId);
        order.setCancelDeadline(LocalDateTime.now().plusMinutes(orderProperties.getPayTimeoutMinutes()));
        if (fulfillmentType == FulfillmentType.PICKUP) {
            order.setPickupSlot(pickupSlot);
            order.setPickupDate(pickupDate);
            order.setPickupCode(pickupCode);
        }
        orderItems.forEach(order::addItem);

        Order saved = orderRepository.save(order);
        deductCartItems(userId, quantities);
        return toDto(saved);
    }

    @Transactional(readOnly = true)
    public PageResult<OrderDto> listForConsumer(String status, String keyword,
                                                LocalDate from, LocalDate to,
                                                int page, int size) {
        Long userId = SecurityUtils.currentUserId();
        int safePage = Math.max(1, page);
        int safeSize = Math.min(50, Math.max(1, size));
        Pageable pageable = PageRequest.of(safePage - 1, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        DateRanges.validate(from, to);
        String normalizedKeyword = keyword == null || keyword.isBlank() ? null : keyword.trim();
        Page<Order> orders = orderRepository.searchForConsumer(
                userId, parseStatus(status), normalizedKeyword,
                DateRanges.startOfDay(from), DateRanges.startOfNextDay(to), pageable);

        return PageResult.of(toDtos(orders.getContent()), orders.getTotalElements(), safePage, safeSize);
    }

    @Transactional(readOnly = true)
    public OrderDto detailForConsumer(String orderNo) {
        Long userId = SecurityUtils.currentUserId();
        Order order = orderRepository.findByOrderNoAndUserId(orderNo, userId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "订单不存在"));
        return toDto(order);
    }

    public OrderDto cancel(String orderNo) {
        Long userId = SecurityUtils.currentUserId();
        Order order = getOwnedForUpdate(orderNo, userId);
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            throw new BusinessException("只有待支付订单可以取消");
        }
        OrderStateMachine.assertTransition(order.getStatus(), OrderStatus.CANCELLED);
        order.setStatus(OrderStatus.CANCELLED);
        return toDto(orderRepository.save(order));
    }

    public OrderDto pay(String orderNo, PayRequest request) {
        Long userId = SecurityUtils.currentUserId();
        Order order = getOwnedForUpdate(orderNo, userId);

        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            if (order.getStatus() == OrderStatus.CANCELLED) {
                throw new BusinessException("订单已取消，不能支付");
            }
            // 已支付过的订单重复支付：幂等返回当前状态，不重复扣库存。
            return toDto(order);
        }

        if (order.getCancelDeadline() != null && order.getCancelDeadline().isBefore(LocalDateTime.now())) {
            throw new BusinessException("订单已超时，请重新下单");
        }
        requireActiveShop(order.getShopId());

        Payment payment = paymentRepository.findByOrderId(order.getId())
                .orElseGet(() -> {
                    Payment created = new Payment();
                    created.setOrderId(order.getId());
                    created.setOrderNo(order.getOrderNo());
                    created.setAmountCents(order.getTotalCents());
                    return created;
                });

        if ("FAILURE".equals(request.result())) {
            payment.setStatus(PaymentStatus.FAILED);
            payment.setPaidAt(null);
            paymentRepository.save(payment);
            return toDto(order);
        }

        List<OrderItem> sortedItems = order.getItems().stream()
                .sorted(Comparator.comparing(OrderItem::getSkuId))
                .toList();
        for (OrderItem item : sortedItems) {
            Sku sku = skuRepository.findForUpdateByIdAndActiveTrue(item.getSkuId())
                    .orElseThrow(() -> new BusinessException("商品规格不存在或已下架"));
            int before = sku.getStock();
            if (before < item.getQuantity()) {
                throw new BusinessException("商品库存不足，请重新下单");
            }
            int after = before - item.getQuantity();
            sku.setStock(after);
            skuRepository.save(sku);
            stockLogService.record(sku, before, after, StockChangeSource.ORDER_PAY,
                    "订单支付扣减：" + order.getOrderNo(), SecurityUtils.currentNicknameOrSystem());
        }

        dailyMenuService.reserveForOrder(order);

        OrderStateMachine.assertTransition(order.getStatus(), OrderStatus.PENDING_SHIPMENT);
        LocalDateTime now = LocalDateTime.now();
        order.setStatus(OrderStatus.PENDING_SHIPMENT);
        order.setPaidAt(now);
        payment.setStatus(PaymentStatus.SUCCESS);
        payment.setPaidAt(now);
        paymentRepository.save(payment);
        Order saved = orderRepository.save(order);
        if (order.getFulfillmentType() == FulfillmentType.PICKUP) {
            messageService.sendToUser(order.getUserId(), MessageType.ORDER, "支付成功，等待取餐",
                    "订单 " + order.getOrderNo() + " 已支付，取餐码 "
                            + order.getPickupCode() + "，自提时段 " + order.getPickupSlot() + "。",
                    "/shop/orders/" + order.getOrderNo());
            messageService.sendToShop(order.getShopId(), MessageType.ORDER, "新自提订单待取餐",
                    "订单 " + order.getOrderNo() + " 已支付，取餐码 "
                            + order.getPickupCode() + "，请在取餐台核销。", "/merchant/pickups");
        } else {
            messageService.sendToUser(order.getUserId(), MessageType.ORDER, "支付成功",
                    "订单 " + order.getOrderNo() + " 已支付，等待商家发货。",
                    "/shop/orders/" + order.getOrderNo());
            messageService.sendToShop(order.getShopId(), MessageType.ORDER, "新订单待发货",
                    "订单 " + order.getOrderNo() + " 已支付，请及时发货。", "/merchant/orders");
        }
        return toDto(saved);
    }

    public OrderDto confirm(String orderNo) {
        Long userId = SecurityUtils.currentUserId();
        Order order = getOwnedForUpdate(orderNo, userId);
        if (order.getFulfillmentType() == FulfillmentType.PICKUP) {
            throw new BusinessException("自提订单由商家核销完成，无需确认收货");
        }
        if (order.getStatus() != OrderStatus.PENDING_RECEIPT) {
            throw new BusinessException("只有待收货订单可以确认收货");
        }
        OrderStateMachine.assertTransition(order.getStatus(), OrderStatus.COMPLETED);
        order.setStatus(OrderStatus.COMPLETED);
        order.setCompletedAt(LocalDateTime.now());
        Order saved = orderRepository.save(order);
        messageService.sendToShop(order.getShopId(), MessageType.ORDER, "订单已完成",
                "订单 " + order.getOrderNo() + " 已确认收货。", "/merchant/orders");
        return toDto(saved);
    }

    public OrderDto completePickup(String orderNo) {
        Long shopId = requireShopId();
        Order order = orderRepository.findForUpdateByOrderNo(orderNo)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "订单不存在"));
        if (!order.getShopId().equals(shopId)) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "订单不存在");
        }
        if (order.getFulfillmentType() != FulfillmentType.PICKUP) {
            throw new BusinessException("该订单不是自提订单");
        }
        if (order.getStatus() == OrderStatus.COMPLETED
                && order.getPickedUpAt() != null) {
            throw new BusinessException(HttpStatus.CONFLICT, "该订单已核销");
        }
        if (order.getStatus() != OrderStatus.PENDING_SHIPMENT) {
            throw new BusinessException(HttpStatus.CONFLICT, "该订单当前不可核销");
        }
        OrderStateMachine.assertTransition(order.getStatus(), OrderStatus.COMPLETED);
        LocalDateTime now = LocalDateTime.now();
        order.setStatus(OrderStatus.COMPLETED);
        order.setCompletedAt(now);
        order.setPickedUpAt(now);
        order.setPickedUpBy(SecurityUtils.currentUserId());
        order.setPickedUpByName(SecurityUtils.currentNicknameOrSystem());
        Order saved = orderRepository.save(order);
        messageService.sendToUser(order.getUserId(), MessageType.ORDER, "取餐已完成",
                "订单 " + order.getOrderNo() + " 的取餐码已核销，祝用餐愉快。",
                "/shop/orders/" + order.getOrderNo());
        return toDto(saved);
    }

    @Transactional(readOnly = true)
    public PageResult<OrderDto> listForMerchant(String status, String keyword,
                                                LocalDate from, LocalDate to,
                                                int page, int size) {
        Long shopId = requireShopId();
        int safePage = Math.max(1, page);
        int safeSize = Math.min(50, Math.max(1, size));
        Pageable pageable = PageRequest.of(safePage - 1, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        DateRanges.validate(from, to);
        String normalizedKeyword = keyword == null || keyword.isBlank() ? null : keyword.trim();
        Page<Order> orders = orderRepository.searchForMerchant(
                shopId, parseStatus(status), normalizedKeyword,
                DateRanges.startOfDay(from), DateRanges.startOfNextDay(to), pageable);

        return PageResult.of(toDtos(orders.getContent()), orders.getTotalElements(), safePage, safeSize);
    }

    @Transactional(readOnly = true)
    public OrderDto detailForMerchant(String orderNo) {
        Long shopId = requireShopId();
        Order order = orderRepository.findByOrderNoAndShopId(orderNo, shopId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "订单不存在"));
        return toDto(order);
    }

    public OrderDto ship(String orderNo, ShipRequest request) {
        Long shopId = requireShopId();
        Order order = orderRepository.findForUpdateByOrderNo(orderNo)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "订单不存在"));
        if (!order.getShopId().equals(shopId)) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "订单不存在");
        }
        if (order.getFulfillmentType() == FulfillmentType.PICKUP) {
            throw new BusinessException("自提订单无需发货，请在取餐台核销");
        }
        if (order.getStatus() != OrderStatus.PENDING_SHIPMENT) {
            throw new BusinessException("只有待发货订单可以发货");
        }
        OrderStateMachine.assertTransition(order.getStatus(), OrderStatus.PENDING_RECEIPT);
        order.setStatus(OrderStatus.PENDING_RECEIPT);
        order.setLogisticsCompany(request.logisticsCompany().trim());
        order.setLogisticsNo(request.logisticsNo().trim());
        order.setShippedAt(LocalDateTime.now());
        order.setAutoConfirmDeadline(LocalDateTime.now().plusMinutes(orderProperties.getAutoConfirmMinutes()));
        Order saved = orderRepository.save(order);
        messageService.sendToUser(order.getUserId(), MessageType.ORDER, "商家已发货",
                "订单 " + order.getOrderNo() + " 已发货：" + order.getLogisticsCompany()
                        + " " + order.getLogisticsNo() + "。",
                "/shop/orders/" + order.getOrderNo());
        return toDto(saved);
    }

    /**
     * 扫描并取消超时未支付订单。由 OrderTimeoutJob 调用。
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public int cancelExpiredOrders(LocalDateTime now) {
        List<Order> candidates = orderRepository
                .findTop100ByStatusAndCancelDeadlineBefore(OrderStatus.PENDING_PAYMENT, now);
        int cancelled = 0;
        for (Order candidate : candidates) {
            try {
                Boolean done = requiresNewTx.execute(status -> {
                    Optional<Order> locked = orderRepository.findForUpdateByOrderNo(candidate.getOrderNo());
                    if (locked.isEmpty()) {
                        return Boolean.FALSE;
                    }
                    Order order = locked.get();
                    if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
                        return Boolean.FALSE;
                    }
                    OrderStateMachine.assertTransition(order.getStatus(), OrderStatus.CANCELLED);
                    order.setStatus(OrderStatus.CANCELLED);
                    orderRepository.save(order);
                    messageService.sendToUser(order.getUserId(), MessageType.ORDER, "订单已超时取消",
                            "订单 " + order.getOrderNo() + " 超过支付时限，已自动取消，库存未扣减。",
                            "/shop/orders/" + order.getOrderNo());
                    return Boolean.TRUE;
                });
                if (Boolean.TRUE.equals(done)) {
                    cancelled++;
                }
            } catch (Exception ex) {
                log.error("超时取消订单失败：{}", candidate.getOrderNo(), ex);
            }
        }
        return cancelled;
    }

    /**
     * 扫描并发货后超时未确认收货的订单，自动完成。由 OrderTimeoutJob 调用。
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public int autoConfirmExpiredOrders(LocalDateTime now) {
        List<Order> candidates = orderRepository
                .findTop100ByStatusAndAutoConfirmDeadlineBefore(OrderStatus.PENDING_RECEIPT, now);
        int completed = 0;
        for (Order candidate : candidates) {
            try {
                Boolean done = requiresNewTx.execute(status -> {
                    Optional<Order> locked = orderRepository.findForUpdateByOrderNo(candidate.getOrderNo());
                    if (locked.isEmpty()) {
                        return Boolean.FALSE;
                    }
                    Order order = locked.get();
                    if (order.getStatus() != OrderStatus.PENDING_RECEIPT) {
                        return Boolean.FALSE;
                    }
                    OrderStateMachine.assertTransition(order.getStatus(), OrderStatus.COMPLETED);
                    order.setStatus(OrderStatus.COMPLETED);
                    order.setCompletedAt(now);
                    orderRepository.save(order);
                    messageService.sendToUser(order.getUserId(), MessageType.ORDER, "订单已自动确认收货",
                            "订单 " + order.getOrderNo() + " 超过确认时限，已自动确认收货，可申请售后或评价。",
                            "/shop/orders/" + order.getOrderNo());
                    messageService.sendToShop(order.getShopId(), MessageType.ORDER, "订单已完成",
                            "订单 " + order.getOrderNo() + " 已自动确认收货。", "/merchant/orders");
                    return Boolean.TRUE;
                });
                if (Boolean.TRUE.equals(done)) {
                    completed++;
                }
            } catch (Exception ex) {
                log.error("超时自动确认收货失败：{}", candidate.getOrderNo(), ex);
            }
        }
        return completed;
    }

    private Order getOwnedForUpdate(String orderNo, Long userId) {
        Order order = orderRepository.findForUpdateByOrderNo(orderNo)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "订单不存在"));
        if (!order.getUserId().equals(userId)) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "订单不存在");
        }
        return order;
    }

    private Long requireShopId() {
        Long shopId = SecurityUtils.currentShopId();
        if (shopId == null) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "商家账号未绑定店铺");
        }
        return shopId;
    }

    private void deductCartItems(Long userId, Map<Long, Integer> quantities) {
        for (Map.Entry<Long, Integer> entry : quantities.entrySet()) {
            Optional<CartItem> cartItem = cartItemRepository.findByUserIdAndSkuId(userId, entry.getKey());
            if (cartItem.isEmpty()) {
                continue;
            }
            CartItem item = cartItem.get();
            int remaining = item.getQuantity() - entry.getValue();
            if (remaining <= 0) {
                cartItemRepository.delete(item);
            } else {
                item.setQuantity(remaining);
                cartItemRepository.save(item);
            }
        }
    }

    private OrderStatus parseStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        try {
            return OrderStatus.valueOf(status);
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("订单状态不正确");
        }
    }

    private FulfillmentType parseFulfillment(String raw) {
        if (raw == null || raw.isBlank()) {
            return FulfillmentType.DELIVERY;
        }
        try {
            return FulfillmentType.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("取餐方式不正确");
        }
    }

    private String generateOrderNo() {
        for (int attempt = 0; attempt < 5; attempt++) {
            String candidate = "EC"
                    + ORDER_NO_TIME.format(LocalDateTime.now())
                    + String.format("%04d", ThreadLocalRandom.current().nextInt(10_000));
            if (orderRepository.findByOrderNo(candidate).isEmpty()) {
                return candidate;
            }
        }
        throw new BusinessException("订单号生成失败，请重试");
    }

    public List<OrderDto> toDtos(List<Order> orders) {
        if (orders == null || orders.isEmpty()) {
            return List.of();
        }
        Set<Long> shopIds = orders.stream()
                .map(Order::getShopId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> shopNames = shopIds.isEmpty()
                ? Map.of()
                : shopRepository.findAllById(shopIds).stream()
                        .collect(Collectors.toMap(Shop::getId, Shop::getName, (a, b) -> a));

        List<Long> orderIds = orders.stream()
                .map(Order::getId)
                .filter(Objects::nonNull)
                .toList();
        Map<Long, AfterSale> afterSalesByOrderId = orderIds.isEmpty()
                ? Map.of()
                : afterSaleRepository.findByOrderIdIn(orderIds).stream()
                        .collect(Collectors.toMap(AfterSale::getOrderId, Function.identity(), (a, b) -> a));

        return orders.stream()
                .map(order -> toDto(
                        order,
                        shopNames.get(order.getShopId()),
                        afterSalesByOrderId.get(order.getId())))
                .toList();
    }

    public OrderDto toDto(Order order) {
        String shopName = order.getShopId() == null
                ? null
                : shopRepository.findById(order.getShopId()).map(Shop::getName).orElse(null);
        AfterSale afterSale = order.getId() == null
                ? null
                : afterSaleRepository.findByOrderId(order.getId()).orElse(null);
        return toDto(order, shopName, afterSale);
    }

    private OrderDto toDto(Order order, String shopName, AfterSale afterSale) {
        List<OrderItemDto> items = order.getItems().stream()
                .map(item -> new OrderItemDto(
                        item.getId(),
                        item.getSpuId(),
                        item.getSkuId(),
                        item.getSpuTitle(),
                        item.getSkuName(),
                        item.getMainImage(),
                        item.getPriceCents(),
                        item.getQuantity(),
                        item.getSubtotalCents(),
                        item.isReviewed()))
                .toList();

        String statusLabel = order.getFulfillmentType() == FulfillmentType.PICKUP
                && order.getStatus() == OrderStatus.PENDING_SHIPMENT
                ? "待取餐" : order.getStatus().getLabel();
        return new OrderDto(
                order.getOrderNo(),
                order.getStatus().name(),
                statusLabel,
                order.getFulfillmentType().name(),
                order.getFulfillmentType().getLabel(),
                order.getPickupSlot(),
                order.getPickupDate(),
                order.getPickupCode(),
                order.getPickedUpAt(),
                order.getTotalCents(),
                order.getReceiver(),
                order.getPhone(),
                order.getAddressLine(),
                order.getLogisticsCompany(),
                order.getLogisticsNo(),
                order.getCreatedAt(),
                order.getPaidAt(),
                order.getShippedAt(),
                order.getCompletedAt(),
                order.getCancelDeadline(),
                order.getAutoConfirmDeadline(),
                items,
                reviewDeadline(order, afterSale),
                order.getUserId(),
                order.getShopId(),
                shopName
        );
    }

    private void requireActiveShop(Long shopId) {
        if (shopId == null) {
            throw new BusinessException("店铺不存在");
        }
        Shop shop = shopRepository.findById(shopId)
                .orElseThrow(() -> new BusinessException("店铺已停用"));
        if (shop.getStatus() != ShopStatus.ACTIVE) {
            throw new BusinessException("店铺已停用");
        }
    }

    private LocalDateTime reviewDeadline(Order order, AfterSale afterSale) {
        LocalDateTime base = order.getCompletedAt();
        if (afterSale != null
                && afterSale.getType() == AfterSaleType.EXCHANGE
                && afterSale.getStatus() == com.ec.platform.state.AfterSaleStatus.COMPLETED
                && afterSale.getCompletedAt() != null
                && (base == null || afterSale.getCompletedAt().isAfter(base))) {
            base = afterSale.getCompletedAt();
        }
        return base == null ? null : base.plusDays(30);
    }
}
