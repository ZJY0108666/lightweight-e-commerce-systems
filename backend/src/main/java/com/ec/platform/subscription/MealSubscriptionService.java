package com.ec.platform.subscription;

import com.ec.platform.catalog.Shop;
import com.ec.platform.catalog.ShopRepository;
import com.ec.platform.catalog.ShopStatus;
import com.ec.platform.catalog.Sku;
import com.ec.platform.catalog.SkuRepository;
import com.ec.platform.catalog.Spu;
import com.ec.platform.catalog.SpuRepository;
import com.ec.platform.catalog.SpuStatus;
import com.ec.platform.common.BusinessException;
import com.ec.platform.common.SecurityUtils;
import com.ec.platform.message.MessageService;
import com.ec.platform.message.MessageType;
import com.ec.platform.pickup.PickupSlotService;
import com.ec.platform.user.User;
import com.ec.platform.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
@Transactional
public class MealSubscriptionService {

    private static final int MAX_ACTIVE_PER_USER = 3;
    private static final int MAX_QUANTITY_PER_SUBSCRIPTION = 5;

    private static final List<String> WEEKDAYS = List.of(
            "MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN"
    );

    private final MealSubscriptionRepository subscriptionRepository;
    private final SpuRepository spuRepository;
    private final SkuRepository skuRepository;
    private final UserRepository userRepository;
    private final MessageService messageService;
    private final ShopRepository shopRepository;
    private final PickupSlotService pickupSlotService;

    public MealSubscriptionService(MealSubscriptionRepository subscriptionRepository,
                                   SpuRepository spuRepository,
                                   SkuRepository skuRepository,
                                   UserRepository userRepository,
                                   MessageService messageService,
                                   ShopRepository shopRepository,
                                   PickupSlotService pickupSlotService) {
        this.subscriptionRepository = subscriptionRepository;
        this.spuRepository = spuRepository;
        this.skuRepository = skuRepository;
        this.userRepository = userRepository;
        this.messageService = messageService;
        this.shopRepository = shopRepository;
        this.pickupSlotService = pickupSlotService;
    }

    public SubscriptionDto create(CreateSubscriptionRequest request) {
        Long userId = SecurityUtils.currentUserId();
        if (request.quantity() > MAX_QUANTITY_PER_SUBSCRIPTION) {
            throw new BusinessException("单个订阅最多 " + MAX_QUANTITY_PER_SUBSCRIPTION + " 份");
        }
        if (subscriptionRepository.countByUserIdAndStatus(userId, SubscriptionStatus.ACTIVE) >= MAX_ACTIVE_PER_USER) {
            throw new BusinessException("每位用户最多同时持有 " + MAX_ACTIVE_PER_USER + " 个生效中的午餐订阅");
        }
        Spu spu = spuRepository.findByIdAndStatus(request.spuId(), SpuStatus.ON_SALE)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "商品不存在或已下架"));
        Long shopId = spu.getShop().getId();
        requireActiveShop(shopId);
        String slot = request.pickupSlot().trim();
        pickupSlotService.requireSlot(shopId, slot);
        if (request.startDate().isBefore(LocalDate.now())) {
            throw new BusinessException("开始日期不能早于今天");
        }
        List<String> weekdays = normalizeWeekdays(request.weekdays());
        pickupSlotService.ensureCapacity(shopId, slot, weekdays, request.quantity());
        long unitPriceCents = skuRepository.findActiveBySpuIds(List.of(spu.getId())).stream()
                .mapToLong(Sku::getPriceCents)
                .min()
                .orElse(0L);
        long weeklyPriceCents = unitPriceCents * request.quantity() * weekdays.size();

        MealSubscription subscription = new MealSubscription();
        subscription.setUserId(userId);
        subscription.setShopId(shopId);
        subscription.setSpuId(spu.getId());
        subscription.setSpuTitle(spu.getTitle());
        subscription.setPickupSlot(slot);
        subscription.setWeekdays(String.join(",", weekdays));
        subscription.setStartDate(request.startDate());
        subscription.setQuantity(request.quantity());
        subscription.setUnitPriceCents(unitPriceCents);
        subscription.setWeeklyPriceCents(weeklyPriceCents);
        subscription.setPaidAt(LocalDateTime.now());
        subscription.setStatus(SubscriptionStatus.ACTIVE);
        MealSubscription saved = subscriptionRepository.save(subscription);
        messageService.sendToUser(userId, MessageType.SYSTEM, "午餐订阅已生效",
                "你已订阅「" + spu.getTitle() + "」，自提时段 " + slot
                        + "；可在个人中心暂停或取消。", "/shop/profile?tab=subscriptions");
        return toDto(saved);
    }

    @Transactional(readOnly = true)
    public List<SubscriptionDto> mine() {
        Long userId = SecurityUtils.currentUserId();
        return subscriptionRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(this::toDto)
                .toList();
    }

    public SubscriptionDto pause(Long id) {
        MealSubscription subscription = ownSubscription(id);
        if (subscription.getStatus() != SubscriptionStatus.ACTIVE) {
            throw new BusinessException("只有生效中的订阅可以暂停");
        }
        subscription.setStatus(SubscriptionStatus.PAUSED);
        return toDto(subscriptionRepository.save(subscription));
    }

    public SubscriptionDto resume(Long id) {
        MealSubscription subscription = ownSubscription(id);
        if (subscription.getStatus() != SubscriptionStatus.PAUSED) {
            throw new BusinessException("只有已暂停的订阅可以恢复");
        }
        if (subscriptionRepository.countByUserIdAndStatus(
                subscription.getUserId(), SubscriptionStatus.ACTIVE) >= MAX_ACTIVE_PER_USER) {
            throw new BusinessException("每位用户最多同时持有 " + MAX_ACTIVE_PER_USER + " 个生效中的午餐订阅");
        }
        requireActiveShop(subscription.getShopId());
        pickupSlotService.ensureCapacity(subscription.getShopId(), subscription.getPickupSlot(),
                splitWeekdays(subscription.getWeekdays()), subscription.getQuantity());
        subscription.setStatus(SubscriptionStatus.ACTIVE);
        return toDto(subscriptionRepository.save(subscription));
    }

    public SubscriptionDto cancel(Long id) {
        MealSubscription subscription = ownSubscription(id);
        if (subscription.getStatus() == SubscriptionStatus.CANCELLED) {
            throw new BusinessException("订阅已取消");
        }
        subscription.setStatus(SubscriptionStatus.CANCELLED);
        return toDto(subscriptionRepository.save(subscription));
    }

    @Transactional(readOnly = true)
    public MerchantSubscriptionListDto merchantList(LocalDate date) {
        Long shopId = SecurityUtils.currentShopId();
        if (shopId == null) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "商家账号未绑定店铺");
        }
        LocalDate target = date == null ? LocalDate.now() : date;
        String weekday = target.getDayOfWeek().name().substring(0, 3);
        List<MerchantSubscriptionDto> subscriptions = new ArrayList<>();
        int total = 0;
        for (MealSubscription subscription : subscriptionRepository
                .findByShopIdAndStatusOrderByCreatedAtDesc(shopId, SubscriptionStatus.ACTIVE)) {
            if (subscription.getStartDate().isAfter(target)
                    || !splitWeekdays(subscription.getWeekdays()).contains(weekday)) {
                continue;
            }
            User user = userRepository.findById(subscription.getUserId()).orElse(null);
            subscriptions.add(new MerchantSubscriptionDto(
                    subscription.getId(),
                    user == null ? "（用户已删除）" : user.getNickname(),
                    user == null ? "" : user.getPhone(),
                    subscription.getSpuId(),
                    subscription.getSpuTitle(),
                    subscription.getPickupSlot(),
                    splitWeekdays(subscription.getWeekdays()),
                    subscription.getStartDate(),
                    subscription.getQuantity(),
                    subscription.getStatus(),
                    subscription.getStatus().getLabel()
            ));
            total += subscription.getQuantity();
        }
        subscriptions.sort(Comparator.comparing(MerchantSubscriptionDto::pickupSlot)
                .thenComparing(MerchantSubscriptionDto::spuTitle));
        return new MerchantSubscriptionListDto(target, total, subscriptions);
    }

    private MealSubscription ownSubscription(Long id) {
        Long userId = SecurityUtils.currentUserId();
        return subscriptionRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "订阅不存在"));
    }

    private void requireActiveShop(Long shopId) {
        if (shopId == null) {
            throw new BusinessException("店铺已停用");
        }
        Shop shop = shopRepository.findById(shopId)
                .orElseThrow(() -> new BusinessException("店铺已停用"));
        if (shop.getStatus() != ShopStatus.ACTIVE) {
            throw new BusinessException("店铺已停用");
        }
    }

    private List<String> normalizeWeekdays(List<String> weekdays) {
        Set<String> normalized = new LinkedHashSet<>();
        for (String weekday : weekdays) {
            if (weekday == null || weekday.isBlank()) {
                continue;
            }
            String code = weekday.trim().toUpperCase(Locale.ROOT);
            if (!WEEKDAYS.contains(code)) {
                throw new BusinessException("取餐日不正确");
            }
            normalized.add(code);
        }
        if (normalized.isEmpty()) {
            throw new BusinessException("请至少选择一个取餐日");
        }
        return WEEKDAYS.stream().filter(normalized::contains).toList();
    }

    private List<String> splitWeekdays(String value) {
        return value == null || value.isBlank() ? List.of() : List.of(value.split(","));
    }

    private SubscriptionDto toDto(MealSubscription subscription) {
        Shop shop = shopRepository.findById(subscription.getShopId()).orElse(null);
        return new SubscriptionDto(
                subscription.getId(),
                subscription.getSpuId(),
                subscription.getSpuTitle(),
                subscription.getPickupSlot(),
                splitWeekdays(subscription.getWeekdays()),
                subscription.getStartDate(),
                subscription.getQuantity(),
                subscription.getUnitPriceCents(),
                subscription.getWeeklyPriceCents(),
                subscription.getPaidAt(),
                subscription.getStatus(),
                subscription.getStatus().getLabel(),
                subscription.getCreatedAt(),
                subscription.getShopId(),
                shop == null ? null : shop.getName()
        );
    }
}
