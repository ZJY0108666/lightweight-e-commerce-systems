package com.ec.platform.pickup;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ShopPickupSlotRepository extends JpaRepository<ShopPickupSlot, Long> {

    List<ShopPickupSlot> findByShopIdOrderBySortOrderAscIdAsc(Long shopId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from ShopPickupSlot s where s.shopId = :shopId and s.slot = :slot")
    Optional<ShopPickupSlot> findForUpdateByShopIdAndSlot(@Param("shopId") Long shopId,
                                                          @Param("slot") String slot);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from ShopPickupSlot s where s.shopId = :shopId")
    void deleteByShopId(@Param("shopId") Long shopId);
}
