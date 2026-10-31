package com.ec.platform.review;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ReviewRepository extends JpaRepository<Review, Long> {

    Optional<Review> findByOrderItemId(Long orderItemId);

    boolean existsByOrderItemId(Long orderItemId);

    List<Review> findByOrderIdOrderByIdAsc(Long orderId);

    List<Review> findByOrderIdAndUserIdOrderByIdAsc(Long orderId, Long userId);

    Page<Review> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    Page<Review> findBySpuIdAndHiddenFalseOrderByCreatedAtDesc(Long spuId, Pageable pageable);

    @Query("select avg(r.rating) from Review r where r.spuId = :spuId and r.hidden = false")
    Double averageRating(@Param("spuId") Long spuId);

    long countBySpuIdAndHiddenFalse(Long spuId);

    @Query("""
            select r from Review r
            where r.shopId = :shopId
              and (:keyword is null
                   or lower(r.spuTitle) like lower(concat('%', :keyword, '%'))
                   or lower(r.content) like lower(concat('%', :keyword, '%')))
              and (:replied is null
                   or (:replied = true and exists (select 1 from ReviewReply rr where rr.reviewId = r.id))
                   or (:replied = false and not exists (select 1 from ReviewReply rr where rr.reviewId = r.id)))
            order by r.createdAt desc
            """)
    Page<Review> searchForMerchant(@Param("shopId") Long shopId,
                                   @Param("replied") Boolean replied,
                                   @Param("keyword") String keyword,
                                   Pageable pageable);

    @Query("""
            select r from Review r
            where (:hidden is null or r.hidden = :hidden)
              and (:keyword is null
                   or lower(r.spuTitle) like lower(concat('%', :keyword, '%'))
                   or lower(r.content) like lower(concat('%', :keyword, '%'))
                   or lower(r.userNickname) like lower(concat('%', :keyword, '%'))
                   or lower(r.orderNo) like lower(concat('%', :keyword, '%')))
            order by r.createdAt desc
            """)
    Page<Review> searchForAdmin(@Param("hidden") Boolean hidden,
                                @Param("keyword") String keyword,
                                Pageable pageable);

    long countByHiddenTrue();

    long countByShopId(Long shopId);

    long countByShopIdAndHiddenFalse(Long shopId);

    @Query("select count(r) from Review r where r.shopId = :shopId and not exists " +
            "(select 1 from ReviewReply rr where rr.reviewId = r.id)")
    long countUnrepliedByShopId(@Param("shopId") Long shopId);
}
