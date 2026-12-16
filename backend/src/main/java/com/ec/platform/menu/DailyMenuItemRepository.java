package com.ec.platform.menu;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface DailyMenuItemRepository extends JpaRepository<DailyMenuItem, Long> {

    List<DailyMenuItem> findByMenuIdOrderBySortOrderAscIdAsc(Long menuId);

    Optional<DailyMenuItem> findByMenuIdAndSpuId(Long menuId, Long spuId);

    @Modifying(flushAutomatically = true)
    @Query("""
            update DailyMenuItem m
            set m.soldCount = m.soldCount + :quantity
            where m.menuId = :menuId
              and m.spuId = :spuId
              and m.soldCount + :quantity + :reserved <= m.quota
            """)
    int reserve(@Param("menuId") Long menuId,
                @Param("spuId") Long spuId,
                @Param("quantity") int quantity,
                @Param("reserved") int reserved);

    @Modifying(flushAutomatically = true)
    @Query("""
            update DailyMenuItem m
            set m.soldCount = case when m.soldCount >= :quantity then m.soldCount - :quantity else 0 end
            where m.menuId = :menuId
              and m.spuId = :spuId
            """)
    int release(@Param("menuId") Long menuId,
                @Param("spuId") Long spuId,
                @Param("quantity") int quantity);
}
