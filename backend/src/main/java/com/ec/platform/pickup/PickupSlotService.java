package com.ec.platform.pickup;

import com.ec.platform.common.BusinessException;
import com.ec.platform.order.FulfillmentType;
import com.ec.platform.order.OrderRepository;
import com.ec.platform.state.OrderStatus;
import com.ec.platform.subscription.MealSubscription;
import com.ec.platform.subscription.MealSubscriptionRepository;
import com.ec.platform.subscription.SubscriptionPortionService;
import com.ec.platform.subscription.SubscriptionStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 商家自提时段容量：容量按「时段 × 星期」控制，订阅创建/恢复时校验；
 * 未配置时使用默认三档、每档 20 份。
 */
@Service
@Transactional
public class PickupSlotService {

    public static final List<String> DEFAULT_SLOTS = List.of(
            "11:30-12:00", "12:00-12:30", "12:30-13:00"
    );
    public static final int DEFAULT_CAPACITY = 20;

    private static final Map<String, String> WEEKDAY_LABELS = Map.of(
            "MON", "一", "TUE", "二", "WED", "三", "THU", "四",
            "FRI", "五", "SAT", "六", "SUN", "日"
    );

    private final ShopPickupSlotRepository slotRepository;
    private final MealSubscriptionRepository subscriptionRepository;
    private final SubscriptionPortionService subscriptionPortionService;
    private final OrderRepository orderRepository;

    public PickupSlotService(ShopPickupSlotRepository slotRepository,
                             MealSubscriptionRepository subscriptionRepository,
                             SubscriptionPortionService subscriptionPortionService,
                             OrderRepository orderRepository) {
        this.slotRepository = slotRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.subscriptionPortionService = subscriptionPortionService;
        this.orderRepository = orderRepository;
    }

    @Transactional(readOnly = true)
    public List<SlotConfig> slots(Long shopId) {
        List<ShopPickupSlot> rows = slotRepository.findByShopIdOrderBySortOrderAscIdAsc(shopId);
        if (rows.isEmpty()) {
            return DEFAULT_SLOTS.stream()
                    .map(slot -> new SlotConfig(slot, DEFAULT_CAPACITY))
                    .toList();
        }
        return rows.stream()
                .map(row -> new SlotConfig(row.getSlot(), row.getCapacity()))
                .toList();
    }

    @Transactional(readOnly = true)
    public SlotConfig requireSlot(Long shopId, String slot) {
        String normalized = slot == null ? "" : slot.trim();
        return slots(shopId).stream()
                .filter(config -> config.slot().equals(normalized))
                .findFirst()
                .orElseThrow(() -> new BusinessException("自提时段不正确"));
    }

    public void ensureCapacity(Long shopId, String slot, List<String> weekdays, int quantity) {
        ShopPickupSlot lockedSlot = lockSlot(shopId, slot);
        String normalized = lockedSlot.getSlot();
        int capacity = lockedSlot.getCapacity();
        List<MealSubscription> active = subscriptionRepository
                .findByShopIdAndStatusOrderByCreatedAtDesc(shopId, SubscriptionStatus.ACTIVE);
        for (String weekday : weekdays) {
            int booked = active.stream()
                    .filter(subscription -> normalized.equals(subscription.getPickupSlot()))
                    .filter(subscription -> splitWeekdays(subscription.getWeekdays()).contains(weekday))
                    .mapToInt(MealSubscription::getQuantity)
                    .sum();
            if (booked + quantity > capacity) {
                throw new BusinessException("「" + normalized + "」周"
                        + WEEKDAY_LABELS.getOrDefault(weekday, weekday)
                        + "容量不足，剩余 " + Math.max(0, capacity - booked) + " 份");
            }
        }
    }

    @Transactional(readOnly = true)
    public List<PickupSlotDto> slotsForDate(Long shopId, LocalDate date) {
        List<MealSubscription> active = subscriptionPortionService.activeForDate(shopId, date);
        List<PickupSlotDto> result = new ArrayList<>();
        for (SlotConfig config : slots(shopId)) {
            int subscriptionBooked = active.stream()
                    .filter(subscription -> config.slot().equals(subscription.getPickupSlot()))
                    .mapToInt(MealSubscription::getQuantity)
                    .sum();
            int orderBooked = orderRepository.sumPickupPortions(
                    shopId, FulfillmentType.PICKUP, date, config.slot(),
                    List.of(OrderStatus.PENDING_PAYMENT, OrderStatus.PENDING_SHIPMENT));
            int booked = subscriptionBooked + orderBooked;
            result.add(new PickupSlotDto(
                    config.slot(),
                    config.capacity(),
                    booked,
                    Math.max(0, config.capacity() - booked)
            ));
        }
        return result;
    }

    public void ensureOrderCapacity(Long shopId, LocalDate date, String slot, int quantity) {
        ShopPickupSlot lockedSlot = lockSlot(shopId, slot);
        String normalized = lockedSlot.getSlot();
        int capacity = lockedSlot.getCapacity();
        int subscriptionBooked = subscriptionPortionService.activeForDate(shopId, date).stream()
                .filter(subscription -> normalized.equals(subscription.getPickupSlot()))
                .mapToInt(MealSubscription::getQuantity)
                .sum();
        int orderBooked = orderRepository.sumPickupPortions(
                shopId, FulfillmentType.PICKUP, date, normalized,
                List.of(OrderStatus.PENDING_PAYMENT, OrderStatus.PENDING_SHIPMENT));
        int booked = subscriptionBooked + orderBooked;
        if (booked + quantity > capacity) {
            throw new BusinessException("「" + normalized + "」当天容量不足，剩余 "
                    + Math.max(0, capacity - booked) + " 份");
        }
    }

    private ShopPickupSlot lockSlot(Long shopId, String slot) {
        SlotConfig config = requireSlot(shopId, slot);
        String normalized = config.slot();
        return slotRepository.findForUpdateByShopIdAndSlot(shopId, normalized)
                .orElseGet(() -> {
                    if (slotRepository.findByShopIdOrderBySortOrderAscIdAsc(shopId).isEmpty()) {
                        int sortOrder = 0;
                        for (String defaultSlot : DEFAULT_SLOTS) {
                            ShopPickupSlot row = new ShopPickupSlot();
                            row.setShopId(shopId);
                            row.setSlot(defaultSlot);
                            row.setCapacity(DEFAULT_CAPACITY);
                            row.setSortOrder(sortOrder++);
                            slotRepository.save(row);
                        }
                        slotRepository.flush();
                    }
                    return slotRepository.findForUpdateByShopIdAndSlot(shopId, normalized)
                            .orElseThrow(() -> new BusinessException("自提时段不正确"));
                });
    }

    public List<SlotConfig> saveSlots(Long shopId, UpdatePickupSlotsRequest request) {
        Map<String, Integer> requested = new LinkedHashMap<>();
        Set<String> seen = new HashSet<>();
        for (UpdatePickupSlotsRequest.SlotItem item : request.slots()) {
            String slot = item.slot().trim();
            if (!DEFAULT_SLOTS.contains(slot)) {
                throw new BusinessException("不支持的自提时段：" + slot);
            }
            if (!seen.add(slot)) {
                throw new BusinessException("自提时段重复：" + slot);
            }
            requested.put(slot, item.capacity());
        }

        Map<String, Integer> existing = new LinkedHashMap<>();
        for (ShopPickupSlot row : slotRepository.findByShopIdOrderBySortOrderAscIdAsc(shopId)) {
            existing.put(row.getSlot(), row.getCapacity());
        }
        slotRepository.deleteByShopId(shopId);
        int sortOrder = 0;
        for (String slot : DEFAULT_SLOTS) {
            ShopPickupSlot row = new ShopPickupSlot();
            row.setShopId(shopId);
            row.setSlot(slot);
            row.setCapacity(requested.getOrDefault(slot,
                    existing.getOrDefault(slot, DEFAULT_CAPACITY)));
            row.setSortOrder(sortOrder++);
            slotRepository.save(row);
        }
        return slots(shopId);
    }

    private List<String> splitWeekdays(String value) {
        return value == null || value.isBlank()
                ? List.of()
                : List.of(value.split(","));
    }

    public record SlotConfig(String slot, int capacity) {
    }
}
