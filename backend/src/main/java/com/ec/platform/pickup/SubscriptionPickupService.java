package com.ec.platform.pickup;

import com.ec.platform.catalog.Shop;
import com.ec.platform.catalog.ShopRepository;
import com.ec.platform.catalog.ShopStatus;
import com.ec.platform.common.BusinessException;
import com.ec.platform.common.SecurityUtils;
import com.ec.platform.order.FulfillmentType;
import com.ec.platform.order.Order;
import com.ec.platform.order.OrderRepository;
import com.ec.platform.order.OrderService;
import com.ec.platform.state.OrderStatus;
import com.ec.platform.subscription.MealSubscription;
import com.ec.platform.subscription.MealSubscriptionRepository;
import com.ec.platform.subscription.SubscriptionPortionService;
import com.ec.platform.subscription.SubscriptionStatus;
import com.ec.platform.user.User;
import com.ec.platform.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 取餐码：订阅取餐和每日菜单单次自提订单共用一个核销台。
 * 订阅取餐码按「订阅 + 日期」落库；订单取餐码在支付订单创建时生成并存于订单。
 */
@Service
@Transactional
public class SubscriptionPickupService {

    private static final int PICKUP_DAYS = 7;
    private static final List<OrderStatus> PICKUP_ORDER_STATUSES =
            List.of(OrderStatus.PENDING_SHIPMENT, OrderStatus.COMPLETED);

    private final SubscriptionPickupRepository pickupRepository;
    private final MealSubscriptionRepository subscriptionRepository;
    private final SubscriptionPortionService subscriptionPortionService;
    private final ShopRepository shopRepository;
    private final UserRepository userRepository;
    private final PickupSlotService pickupSlotService;
    private final OrderRepository orderRepository;
    private final OrderService orderService;
    private final PickupCodeGenerator pickupCodeGenerator;

    public SubscriptionPickupService(SubscriptionPickupRepository pickupRepository,
                                     MealSubscriptionRepository subscriptionRepository,
                                     SubscriptionPortionService subscriptionPortionService,
                                     ShopRepository shopRepository,
                                     UserRepository userRepository,
                                     PickupSlotService pickupSlotService,
                                     OrderRepository orderRepository,
                                     OrderService orderService,
                                     PickupCodeGenerator pickupCodeGenerator) {
        this.pickupRepository = pickupRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.subscriptionPortionService = subscriptionPortionService;
        this.shopRepository = shopRepository;
        this.userRepository = userRepository;
        this.pickupSlotService = pickupSlotService;
        this.orderRepository = orderRepository;
        this.orderService = orderService;
        this.pickupCodeGenerator = pickupCodeGenerator;
    }

    public List<PickupDto> myPickups(LocalDate date) {
        Long userId = SecurityUtils.currentUserId();
        LocalDate target = validateDate(date);
        List<MealSubscription> active = subscriptionRepository
                .findByUserIdAndStatusOrderByCreatedAtDesc(userId, SubscriptionStatus.ACTIVE)
                .stream()
                .filter(subscription -> !subscription.getStartDate().isAfter(target))
                .filter(subscription -> splitWeekdays(subscription.getWeekdays())
                        .contains(target.getDayOfWeek().name().substring(0, 3)))
                .toList();
        ensurePickups(active, target);
        Set<Long> activeIds = active.stream()
                .map(MealSubscription::getId)
                .collect(Collectors.toSet());
        List<SubscriptionPickup> rows = pickupRepository
                .findByUserIdAndPickupDateOrderByPickupSlotAscIdAsc(userId, target)
                .stream()
                .filter(pickup -> activeIds.contains(pickup.getSubscriptionId()))
                .toList();
        List<Order> orders = orderRepository
                .findByUserIdAndFulfillmentTypeAndPickupDateAndStatusIn(
                        userId, FulfillmentType.PICKUP, target, PICKUP_ORDER_STATUSES)
                .stream()
                .filter(order -> order.getPickupCode() != null)
                .toList();

        Set<Long> shopIds = new HashSet<>();
        rows.forEach(pickup -> shopIds.add(pickup.getShopId()));
        orders.forEach(order -> shopIds.add(order.getShopId()));
        Map<Long, Shop> shops = shopRepository.findAllById(shopIds).stream()
                .collect(Collectors.toMap(Shop::getId, Function.identity()));

        List<PickupDto> result = new ArrayList<>();
        for (SubscriptionPickup pickup : rows) {
            result.add(toPickupDto(pickup, shops));
        }
        for (Order order : orders) {
            result.add(toOrderPickupDto(order, shops));
        }
        result.sort(pickupOrder());
        return result;
    }

    public MerchantPickupListDto merchantList(LocalDate date) {
        Long shopId = requireActiveMerchantShop();
        LocalDate target = validateDate(date);
        List<MealSubscription> active = subscriptionPortionService.activeForDate(shopId, target);
        ensurePickups(active, target);
        Set<Long> activeIds = active.stream()
                .map(MealSubscription::getId)
                .collect(Collectors.toSet());
        List<SubscriptionPickup> rows = pickupRepository
                .findByShopIdAndPickupDateOrderByPickupSlotAscIdAsc(shopId, target)
                .stream()
                .filter(pickup -> activeIds.contains(pickup.getSubscriptionId()))
                .toList();
        List<Order> orders = orderRepository
                .findByShopIdAndFulfillmentTypeAndPickupDateAndStatusIn(
                        shopId, FulfillmentType.PICKUP, target, PICKUP_ORDER_STATUSES)
                .stream()
                .filter(order -> order.getPickupCode() != null)
                .toList();

        Set<Long> userIds = new HashSet<>();
        rows.forEach(pickup -> userIds.add(pickup.getUserId()));
        orders.forEach(order -> userIds.add(order.getUserId()));
        Map<Long, User> users = userRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));

        List<MerchantPickupDto> pickups = new ArrayList<>();
        for (SubscriptionPickup pickup : rows) {
            pickups.add(toMerchantDto(pickup, users));
        }
        for (Order order : orders) {
            pickups.add(toMerchantOrderDto(order, users));
        }
        pickups.sort(Comparator.comparing(MerchantPickupDto::pickupSlot)
                .thenComparing(MerchantPickupDto::source)
                .thenComparing(MerchantPickupDto::code));

        int pendingPickups = (int) pickups.stream()
                .filter(pickup -> pickup.status() == PickupStatus.READY)
                .count();
        int pickedPickups = pickups.size() - pendingPickups;
        int totalPortions = pickups.stream().mapToInt(MerchantPickupDto::quantity).sum();
        int pickedPortions = pickups.stream()
                .filter(pickup -> pickup.status() == PickupStatus.PICKED_UP)
                .mapToInt(MerchantPickupDto::quantity)
                .sum();
        return new MerchantPickupListDto(
                target,
                pickupSlotService.slotsForDate(shopId, target),
                pickups,
                pickups.size(),
                pendingPickups,
                pickedPickups,
                totalPortions,
                pickedPortions
        );
    }

    public MerchantPickupDto checkInByCode(CheckInRequest request) {
        Long shopId = requireActiveMerchantShop();
        LocalDate target = request.date() == null ? LocalDate.now() : request.date();
        String code = request.code().trim();
        Optional<SubscriptionPickup> subscriptionPickup = pickupRepository
                .findByShopIdAndPickupDateAndCode(shopId, target, code);
        if (subscriptionPickup.isPresent()) {
            return checkIn(subscriptionPickup.get());
        }
        Optional<Order> order = orderRepository
                .findByShopIdAndPickupDateAndPickupCode(shopId, target, code)
                .filter(found -> found.getFulfillmentType() == FulfillmentType.PICKUP);
        if (order.isPresent()) {
            orderService.completePickup(order.get().getOrderNo());
            Order updated = orderRepository.findByOrderNo(order.get().getOrderNo())
                    .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "订单不存在"));
            User user = userRepository.findById(updated.getUserId()).orElse(null);
            return toMerchantOrderDto(updated,
                    user == null ? Map.of() : Map.of(user.getId(), user));
        }
        throw new BusinessException(HttpStatus.NOT_FOUND, "取餐码不存在");
    }

    public MerchantPickupDto checkInById(Long id) {
        Long shopId = requireActiveMerchantShop();
        SubscriptionPickup pickup = pickupRepository.findByIdAndShopId(id, shopId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "取餐记录不存在"));
        return checkIn(pickup);
    }

    public MerchantPickupListDto updateSlots(UpdatePickupSlotsRequest request, LocalDate date) {
        Long shopId = requireActiveMerchantShop();
        pickupSlotService.saveSlots(shopId, request);
        return merchantList(date);
    }

    private MerchantPickupDto checkIn(SubscriptionPickup pickup) {
        if (pickup.getStatus() == PickupStatus.PICKED_UP) {
            throw new BusinessException(HttpStatus.CONFLICT, "该取餐码已核销");
        }
        MealSubscription subscription = subscriptionRepository
                .findById(pickup.getSubscriptionId())
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "订阅不存在"));
        if (subscription.getStatus() != SubscriptionStatus.ACTIVE) {
            throw new BusinessException(HttpStatus.CONFLICT, "该订阅已暂停或取消，不能核销");
        }
        pickup.setStatus(PickupStatus.PICKED_UP);
        pickup.setPickedUpAt(LocalDateTime.now());
        pickup.setPickedUpBy(SecurityUtils.currentUserId());
        pickup.setPickedUpByName(SecurityUtils.currentNicknameOrSystem());
        SubscriptionPickup saved = pickupRepository.save(pickup);
        User user = userRepository.findById(saved.getUserId()).orElse(null);
        return toMerchantDto(saved, user == null ? Map.of() : Map.of(user.getId(), user));
    }

    private void ensurePickups(List<MealSubscription> active, LocalDate date) {
        for (MealSubscription subscription : active) {
            if (pickupRepository.findBySubscriptionIdAndPickupDate(subscription.getId(), date)
                    .isPresent()) {
                continue;
            }
            SubscriptionPickup pickup = new SubscriptionPickup();
            pickup.setSubscriptionId(subscription.getId());
            pickup.setUserId(subscription.getUserId());
            pickup.setShopId(subscription.getShopId());
            pickup.setPickupDate(date);
            pickup.setPickupSlot(subscription.getPickupSlot());
            pickup.setSpuId(subscription.getSpuId());
            pickup.setSpuTitle(subscription.getSpuTitle());
            pickup.setQuantity(subscription.getQuantity());
            pickup.setCode(pickupCodeGenerator.generate(subscription.getShopId(), date));
            pickup.setStatus(PickupStatus.READY);
            pickupRepository.save(pickup);
        }
    }

    private PickupDto toPickupDto(SubscriptionPickup pickup, Map<Long, Shop> shops) {
        return new PickupDto(
                pickup.getId(),
                pickup.getCode(),
                pickup.getPickupDate(),
                pickup.getPickupSlot(),
                pickup.getSpuId(),
                pickup.getSpuTitle(),
                pickup.getQuantity(),
                pickup.getStatus(),
                pickup.getStatus().getLabel(),
                "SUBSCRIPTION",
                "订阅",
                String.valueOf(pickup.getSubscriptionId()),
                pickup.getShopId(),
                shops.containsKey(pickup.getShopId())
                        ? shops.get(pickup.getShopId()).getName() : null,
                pickup.getPickedUpAt()
        );
    }

    private PickupDto toOrderPickupDto(Order order, Map<Long, Shop> shops) {
        boolean picked = isPicked(order);
        return new PickupDto(
                order.getId(),
                order.getPickupCode(),
                order.getPickupDate(),
                order.getPickupSlot(),
                null,
                orderTitle(order),
                orderQuantity(order),
                picked ? PickupStatus.PICKED_UP : PickupStatus.READY,
                picked ? "已取餐" : "待取餐",
                "ORDER",
                "订单",
                order.getOrderNo(),
                order.getShopId(),
                shops.containsKey(order.getShopId())
                        ? shops.get(order.getShopId()).getName() : null,
                order.getPickedUpAt()
        );
    }

    private MerchantPickupDto toMerchantDto(SubscriptionPickup pickup, Map<Long, User> users) {
        User user = users.get(pickup.getUserId());
        return new MerchantPickupDto(
                pickup.getId(),
                pickup.getCode(),
                pickup.getPickupDate(),
                pickup.getPickupSlot(),
                pickup.getSpuId(),
                pickup.getSpuTitle(),
                pickup.getQuantity(),
                pickup.getStatus(),
                pickup.getStatus().getLabel(),
                "SUBSCRIPTION",
                "订阅",
                String.valueOf(pickup.getSubscriptionId()),
                user == null ? "顾客" : user.getNickname(),
                user == null ? null : user.getPhone(),
                pickup.getPickedUpAt(),
                pickup.getPickedUpByName()
        );
    }

    private MerchantPickupDto toMerchantOrderDto(Order order, Map<Long, User> users) {
        User user = users.get(order.getUserId());
        boolean picked = isPicked(order);
        return new MerchantPickupDto(
                order.getId(),
                order.getPickupCode(),
                order.getPickupDate(),
                order.getPickupSlot(),
                null,
                orderTitle(order),
                orderQuantity(order),
                picked ? PickupStatus.PICKED_UP : PickupStatus.READY,
                picked ? "已取餐" : "待取餐",
                "ORDER",
                "订单",
                order.getOrderNo(),
                user == null ? "顾客" : user.getNickname(),
                user == null ? null : user.getPhone(),
                order.getPickedUpAt(),
                order.getPickedUpByName()
        );
    }

    private boolean isPicked(Order order) {
        return order.getPickedUpAt() != null || order.getStatus() == OrderStatus.COMPLETED;
    }

    private String orderTitle(Order order) {
        return order.getItems().stream()
                .map(item -> item.getSpuTitle())
                .distinct()
                .collect(Collectors.joining("、"));
    }

    private int orderQuantity(Order order) {
        return order.getItems().stream().mapToInt(item -> item.getQuantity()).sum();
    }

    private Comparator<PickupDto> pickupOrder() {
        return Comparator.comparing(PickupDto::pickupSlot)
                .thenComparing(PickupDto::source)
                .thenComparing(PickupDto::code);
    }

    private LocalDate validateDate(LocalDate date) {
        LocalDate today = LocalDate.now();
        LocalDate target = date == null ? today : date;
        if (target.isBefore(today) || target.isAfter(today.plusDays(PICKUP_DAYS))) {
            throw new BusinessException("只能查看今天起 7 天内的取餐");
        }
        return target;
    }

    private List<String> splitWeekdays(String value) {
        return value == null || value.isBlank()
                ? List.of()
                : List.of(value.split(","));
    }

    private Long requireActiveMerchantShop() {
        Long shopId = SecurityUtils.currentShopId();
        if (shopId == null) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "商家账号未绑定店铺");
        }
        Shop shop = shopRepository.findById(shopId)
                .orElseThrow(() -> new BusinessException(HttpStatus.FORBIDDEN, "店铺不存在"));
        if (shop.getStatus() != ShopStatus.ACTIVE) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "店铺已停用");
        }
        return shopId;
    }
}
