package com.ec.platform.catalog;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SpuRepository extends JpaRepository<Spu, Long> {

    List<Spu> findByStatusOrderByIdDesc(SpuStatus status);

    List<Spu> findByShopIdOrderByIdAsc(Long shopId);

    List<Spu> findByShopIdAndStatusOrderByIdDesc(Long shopId, SpuStatus status);

    List<Spu> findByShopIdAndStatusAndCategoryIdOrderByIdDesc(Long shopId, SpuStatus status, Long categoryId);

    @Query("""
            select s from Spu s
            where s.shop.id = :shopId
              and s.status = :status
              and (lower(s.title) like lower(concat('%', :keyword, '%'))
                   or lower(s.subtitle) like lower(concat('%', :keyword, '%')))
            order by s.id desc
            """)
    List<Spu> searchByKeywordOnlyForShop(@Param("shopId") Long shopId,
                                         @Param("status") SpuStatus status,
                                         @Param("keyword") String keyword);

    @Query("""
            select s from Spu s
            where s.shop.id = :shopId
              and s.status = :status
              and (:categoryId is null or s.category.id = :categoryId)
              and (lower(s.title) like lower(concat('%', :keyword, '%'))
                   or lower(s.subtitle) like lower(concat('%', :keyword, '%')))
            order by s.id desc
            """)
    List<Spu> searchByKeywordForShop(@Param("shopId") Long shopId,
                                     @Param("status") SpuStatus status,
                                     @Param("keyword") String keyword,
                                     @Param("categoryId") Long categoryId);

    Optional<Spu> findByIdAndShopIdAndStatus(Long id, Long shopId, SpuStatus status);

    @Query("""
            select s from Spu s
            where s.shop.id = :shopId
              and (:status is null or s.status = :status)
              and (:keyword is null
                   or lower(s.title) like lower(concat('%', :keyword, '%'))
                   or lower(s.subtitle) like lower(concat('%', :keyword, '%')))
            order by s.id desc
            """)
    Page<Spu> searchForMerchant(@Param("shopId") Long shopId,
                                @Param("status") SpuStatus status,
                                @Param("keyword") String keyword,
                                Pageable pageable);

    @Query("""
            select s from Spu s
            where (:status is null or s.status = :status)
              and (:keyword is null
                   or lower(s.title) like lower(concat('%', :keyword, '%'))
                   or lower(s.shop.name) like lower(concat('%', :keyword, '%')))
            order by s.id desc
            """)
    Page<Spu> searchForAdmin(@Param("status") SpuStatus status,
                             @Param("keyword") String keyword,
                             Pageable pageable);

    Optional<Spu> findByIdAndShopId(Long id, Long shopId);

    long countByShopId(Long shopId);

    long countByStatus(SpuStatus status);

    long countByCategoryId(Long categoryId);

    List<Spu> findByStatusAndCategoryIdOrderByIdDesc(SpuStatus status, Long categoryId);

    @Query("""
            select s from Spu s
            where s.status = :status
              and (:categoryId is null or s.category.id = :categoryId)
              and (lower(s.title) like lower(concat('%', :keyword, '%'))
                   or lower(s.subtitle) like lower(concat('%', :keyword, '%')))
            """)
    List<Spu> searchByKeyword(@Param("status") SpuStatus status,
                              @Param("keyword") String keyword,
                              @Param("categoryId") Long categoryId);

    @Query("""
            select s from Spu s
            where s.status = :status
              and (lower(s.title) like lower(concat('%', :keyword, '%'))
                   or lower(s.subtitle) like lower(concat('%', :keyword, '%')))
            """)
    List<Spu> searchByKeywordOnly(@Param("status") SpuStatus status,
                                  @Param("keyword") String keyword);

    Optional<Spu> findByIdAndStatus(Long id, SpuStatus status);

    @Query("""
            select s from Spu s
            where s.status = :status
              and s.shop.status = com.ec.platform.catalog.ShopStatus.ACTIVE
              and (:categoryId is null or s.category.id = :categoryId)
              and (:keyword is null
                   or lower(s.title) like lower(concat('%', :keyword, '%'))
                   or lower(s.subtitle) like lower(concat('%', :keyword, '%'))
                   or lower(s.shop.name) like lower(concat('%', :keyword, '%')))
            order by s.id desc
            """)
    List<Spu> searchAcrossActiveShops(@Param("status") SpuStatus status,
                                      @Param("keyword") String keyword,
                                      @Param("categoryId") Long categoryId);
}
