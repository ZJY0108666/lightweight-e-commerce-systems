package com.ec.platform.subscription;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 某一天生效的订阅份额。菜单预留与商家备餐单共用这一口径：
 * 订阅状态 ACTIVE、开始日期不晚于当天、星期包含当天。
 */
@Service
@Transactional(readOnly = true)
public class SubscriptionPortionService {

    private final MealSubscriptionRepository subscriptionRepository;

    public SubscriptionPortionService(MealSubscriptionRepository subscriptionRepository) {
        this.subscriptionRepository = subscriptionRepository;
    }

    public List<MealSubscription> activeForDate(Long shopId, LocalDate date) {
        if (shopId == null || date == null) {
            return List.of();
        }
        String weekday = date.getDayOfWeek().name().substring(0, 3);
        return subscriptionRepository
                .findByShopIdAndStatusOrderByCreatedAtDesc(shopId, SubscriptionStatus.ACTIVE)
                .stream()
                .filter(subscription -> subscription.getShopId().equals(shopId))
                .filter(subscription -> !subscription.getStartDate().isAfter(date))
                .filter(subscription -> splitWeekdays(subscription.getWeekdays()).contains(weekday))
                .toList();
    }

    public Map<Long, Integer> portionsBySpu(Long shopId, LocalDate date) {
        Map<Long, Integer> portionsBySpu = new LinkedHashMap<>();
        for (MealSubscription subscription : activeForDate(shopId, date)) {
            portionsBySpu.merge(subscription.getSpuId(), subscription.getQuantity(), Integer::sum);
        }
        return portionsBySpu;
    }

    private List<String> splitWeekdays(String value) {
        return value == null || value.isBlank() ? List.of() : List.of(value.split(","));
    }
}
