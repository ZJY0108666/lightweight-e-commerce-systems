package com.ec.platform.catalog;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SkuRepository extends JpaRepository<Sku, Long> {

    Optional<Sku> findByIdAndActiveTrue(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Sku s where s.id = :id")
    Optional<Sku> findForUpdateById(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Sku s where s.id = :id and s.active = true")
    Optional<Sku> findForUpdateByIdAndActiveTrue(@Param("id") Long id);

    @Modifying(flushAutomatically = true)
    @Query("update Sku s set s.stock = s.stock - :quantity " +
            "where s.id = :id and s.active = true and s.stock >= :quantity")
    int decrementStock(@Param("id") Long id, @Param("quantity") int quantity);

    @Modifying(flushAutomatically = true)
    @Query("update Sku s set s.stock = s.stock + :quantity where s.id = :id")
    int increaseStock(@Param("id") Long id, @Param("quantity") int quantity);

    @Query("select s from Sku s where s.spu.id in :spuIds and s.active = true order by s.priceCents asc")
    List<Sku> findActiveBySpuIds(@Param("spuIds") Collection<Long> spuIds);

    @Query("""
            select s from Sku s
            where s.spu.shop.id = :shopId
              and s.active = true
              and s.stock <= :maxStock
            order by s.stock asc, s.id asc
            """)
    List<Sku> findLowStockByShop(@Param("shopId") Long shopId,
                                 @Param("maxStock") int maxStock);

    @Query("""
            select s from Sku s
            where s.spu.shop.id = :shopId
              and (:keyword is null
                   or lower(s.spu.title) like lower(concat('%', :keyword, '%'))
                   or lower(s.name) like lower(concat('%', :keyword, '%')))
              and (:stockState is null
                   or (:stockState = 'LOW' and s.stock > 0 and s.stock <= 5)
                   or (:stockState = 'OUT' and s.stock <= 0))
            order by s.spu.id desc, s.id asc
            """)
    Page<Sku> searchForMerchant(@Param("shopId") Long shopId,
                                @Param("keyword") String keyword,
                                @Param("stockState") String stockState,
                                Pageable pageable);
}
