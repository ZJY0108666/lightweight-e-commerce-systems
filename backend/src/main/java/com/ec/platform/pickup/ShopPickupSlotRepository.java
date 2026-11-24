package com.ec.platform.pickup;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ShopPickupSlotRepository extends JpaRepository<ShopPickupSlot, Long> {

    List<ShopPickupSlot> findByShopIdOrderBySortOrderAscIdAsc(Long shopId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from ShopPickupSlot s where s.shopId = :shopId")
    void deleteByShopId(@Param("shopId") Long shopId);
}
