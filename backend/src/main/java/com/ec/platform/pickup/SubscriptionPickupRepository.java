package com.ec.platform.pickup;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface SubscriptionPickupRepository extends JpaRepository<SubscriptionPickup, Long> {

    Optional<SubscriptionPickup> findBySubscriptionIdAndPickupDate(Long subscriptionId, LocalDate pickupDate);

    Optional<SubscriptionPickup> findByShopIdAndPickupDateAndCode(Long shopId, LocalDate pickupDate, String code);

    Optional<SubscriptionPickup> findByIdAndShopId(Long id, Long shopId);

    boolean existsByShopIdAndPickupDateAndCode(Long shopId, LocalDate pickupDate, String code);

    List<SubscriptionPickup> findByShopIdAndPickupDateOrderByPickupSlotAscIdAsc(Long shopId, LocalDate pickupDate);

    List<SubscriptionPickup> findByUserIdAndPickupDateOrderByPickupSlotAscIdAsc(Long userId, LocalDate pickupDate);
}
