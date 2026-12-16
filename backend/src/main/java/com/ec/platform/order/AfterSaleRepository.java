package com.ec.platform.order;

import com.ec.platform.state.AfterSaleStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AfterSaleRepository extends JpaRepository<AfterSale, Long> {

    Optional<AfterSale> findByAfterSaleNo(String afterSaleNo);

    Optional<AfterSale> findByOrderId(Long orderId);

    List<AfterSale> findByOrderIdIn(Collection<Long> orderIds);

    Optional<AfterSale> findByAfterSaleNoAndUserId(String afterSaleNo, Long userId);

    Optional<AfterSale> findByAfterSaleNoAndShopId(String afterSaleNo, Long shopId);

    Page<AfterSale> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    Page<AfterSale> findByUserIdAndStatusOrderByCreatedAtDesc(Long userId, AfterSaleStatus status, Pageable pageable);

    Page<AfterSale> findByShopIdOrderByCreatedAtDesc(Long shopId, Pageable pageable);

    Page<AfterSale> findByShopIdAndStatusOrderByCreatedAtDesc(Long shopId, AfterSaleStatus status, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from AfterSale a where a.afterSaleNo = :afterSaleNo")
    Optional<AfterSale> findForUpdateByAfterSaleNo(@Param("afterSaleNo") String afterSaleNo);

    List<AfterSale> findTop100ByStatusAndReviewDeadlineBefore(AfterSaleStatus status, LocalDateTime time);

    List<AfterSale> findTop100ByStatusAndReturnDeadlineBefore(AfterSaleStatus status, LocalDateTime time);

    List<AfterSale> findTop100ByStatusAndReceiptDeadlineBefore(AfterSaleStatus status, LocalDateTime time);

    List<AfterSale> findTop100ByStatusAndReshipRemindAtBeforeAndReshipRemindedFalse(
            AfterSaleStatus status, LocalDateTime time);

    List<AfterSale> findByCreatedAtGreaterThanEqualAndCreatedAtLessThanOrderByCreatedAtAsc(
            LocalDateTime from, LocalDateTime to);

    @Query("""
            select cast(a.createdAt as LocalDate), count(a)
            from AfterSale a
            where a.createdAt >= :from
              and a.createdAt < :to
            group by cast(a.createdAt as LocalDate)
            """)
    List<Object[]> aggregateDailyCount(@Param("from") LocalDateTime from,
                                       @Param("to") LocalDateTime to);

    long countByShopIdAndStatusIn(Long shopId, Collection<AfterSaleStatus> statuses);

    long countByStatus(AfterSaleStatus status);

    @Query("""
            select a from AfterSale a
            where (:status is null or a.status = :status)
              and (:keyword is null
                   or lower(a.afterSaleNo) like lower(concat('%', :keyword, '%'))
                   or lower(a.orderNo) like lower(concat('%', :keyword, '%')))
            order by a.createdAt desc
            """)
    Page<AfterSale> searchForAdmin(@Param("status") AfterSaleStatus status,
                                   @Param("keyword") String keyword,
                                   Pageable pageable);

    @Query("""
            select a from AfterSale a
            where a.userId = :userId
              and (:status is null or a.status = :status)
              and (:from is null or a.createdAt >= :from)
              and (:to is null or a.createdAt < :to)
              and (:keyword is null
                   or lower(a.afterSaleNo) like lower(concat('%', :keyword, '%'))
                   or lower(a.orderNo) like lower(concat('%', :keyword, '%'))
                   or lower(a.reason) like lower(concat('%', :keyword, '%')))
            order by a.createdAt desc
            """)
    Page<AfterSale> searchForConsumer(@Param("userId") Long userId,
                                      @Param("status") AfterSaleStatus status,
                                      @Param("keyword") String keyword,
                                      @Param("from") LocalDateTime from,
                                      @Param("to") LocalDateTime to,
                                      Pageable pageable);

    @Query("""
            select a from AfterSale a
            where a.shopId = :shopId
              and (:status is null or a.status = :status)
              and (:from is null or a.createdAt >= :from)
              and (:to is null or a.createdAt < :to)
              and (:keyword is null
                   or lower(a.afterSaleNo) like lower(concat('%', :keyword, '%'))
                   or lower(a.orderNo) like lower(concat('%', :keyword, '%'))
                   or lower(a.reason) like lower(concat('%', :keyword, '%')))
            order by a.createdAt desc
            """)
    Page<AfterSale> searchForMerchant(@Param("shopId") Long shopId,
                                      @Param("status") AfterSaleStatus status,
                                      @Param("keyword") String keyword,
                                      @Param("from") LocalDateTime from,
                                      @Param("to") LocalDateTime to,
                                      Pageable pageable);
}
