package com.ec.platform.subscription;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MealSubscriptionRepository extends JpaRepository<MealSubscription, Long> {

    List<MealSubscription> findByUserIdOrderByCreatedAtDesc(Long userId);

    List<MealSubscription> findByUserIdAndStatusOrderByCreatedAtDesc(Long userId, SubscriptionStatus status);

    List<MealSubscription> findByStatusOrderByCreatedAtDesc(SubscriptionStatus status);

    List<MealSubscription> findByShopIdAndStatusOrderByCreatedAtDesc(Long shopId, SubscriptionStatus status);

    long countByShopIdAndStatus(Long shopId, SubscriptionStatus status);

    long countByUserIdAndStatus(Long userId, SubscriptionStatus status);

    Optional<MealSubscription> findByIdAndUserId(Long id, Long userId);
}
