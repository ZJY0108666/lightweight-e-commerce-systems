package com.ec.platform.order;

import com.ec.platform.state.OrderStatus;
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

public interface OrderRepository extends JpaRepository<Order, Long> {

    Optional<Order> findByOrderNo(String orderNo);

    Optional<Order> findByOrderNoAndUserId(String orderNo, Long userId);

    Optional<Order> findByOrderNoAndShopId(String orderNo, Long shopId);

    Optional<Order> findByUserIdAndClientRequestId(Long userId, String clientRequestId);

    Page<Order> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    Page<Order> findByUserIdAndStatusOrderByCreatedAtDesc(Long userId, OrderStatus status, Pageable pageable);

    Page<Order> findByShopIdOrderByCreatedAtDesc(Long shopId, Pageable pageable);

    List<Order> findByShopId(Long shopId);

    Page<Order> findByShopIdAndStatusOrderByCreatedAtDesc(Long shopId, OrderStatus status, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Order o where o.orderNo = :orderNo")
    Optional<Order> findForUpdateByOrderNo(@Param("orderNo") String orderNo);

    List<Order> findTop100ByStatusAndCancelDeadlineBefore(OrderStatus status, LocalDateTime time);

    List<Order> findTop100ByStatusAndAutoConfirmDeadlineBefore(OrderStatus status, LocalDateTime time);

    List<Order> findByCreatedAtGreaterThanEqualAndCreatedAtLessThanOrderByCreatedAtAsc(
            LocalDateTime from, LocalDateTime to);

    List<Order> findByShopIdAndCreatedAtGreaterThanEqualAndCreatedAtLessThanOrderByCreatedAtAsc(
            Long shopId, LocalDateTime from, LocalDateTime to);

    long countByShopId(Long shopId);

    long countByShopIdAndStatus(Long shopId, OrderStatus status);

    long countByShopIdAndStatusIn(Long shopId, Collection<OrderStatus> statuses);

    @Query("select coalesce(sum(o.totalCents), 0) from Order o where o.shopId = :shopId and o.status in :statuses")
    long sumRevenueByShop(@Param("shopId") Long shopId,
                          @Param("statuses") Collection<OrderStatus> statuses);

    @Query("""
            select o from Order o
            where (:status is null or o.status = :status)
              and (:keyword is null
                   or lower(o.orderNo) like lower(concat('%', :keyword, '%'))
                   or lower(o.receiver) like lower(concat('%', :keyword, '%'))
                   or lower(o.phone) like lower(concat('%', :keyword, '%')))
            order by o.createdAt desc
            """)
    Page<Order> searchForAdmin(@Param("status") OrderStatus status,
                               @Param("keyword") String keyword,
                               Pageable pageable);

    @Query("""
            select o from Order o
            where o.userId = :userId
              and (:status is null or o.status = :status)
              and (:from is null or o.createdAt >= :from)
              and (:to is null or o.createdAt < :to)
              and (:keyword is null
                   or lower(o.orderNo) like lower(concat('%', :keyword, '%'))
                   or lower(o.receiver) like lower(concat('%', :keyword, '%')))
            order by o.createdAt desc
            """)
    Page<Order> searchForConsumer(@Param("userId") Long userId,
                                  @Param("status") OrderStatus status,
                                  @Param("keyword") String keyword,
                                  @Param("from") LocalDateTime from,
                                  @Param("to") LocalDateTime to,
                                  Pageable pageable);

    @Query("""
            select o from Order o
            where o.shopId = :shopId
              and (:status is null or o.status = :status)
              and (:from is null or o.createdAt >= :from)
              and (:to is null or o.createdAt < :to)
              and (:keyword is null
                   or lower(o.orderNo) like lower(concat('%', :keyword, '%'))
                   or lower(o.receiver) like lower(concat('%', :keyword, '%'))
                   or lower(o.phone) like lower(concat('%', :keyword, '%')))
            order by o.createdAt desc
            """)
    Page<Order> searchForMerchant(@Param("shopId") Long shopId,
                                  @Param("status") OrderStatus status,
                                  @Param("keyword") String keyword,
                                  @Param("from") LocalDateTime from,
                                  @Param("to") LocalDateTime to,
                                  Pageable pageable);

    long countByStatus(OrderStatus status);

    @Query("select coalesce(sum(o.totalCents), 0) from Order o where o.status in :statuses")
    long sumRevenue(@Param("statuses") Collection<OrderStatus> statuses);
}
