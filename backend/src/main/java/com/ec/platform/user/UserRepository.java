package com.ec.platform.user;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByUsername(String username);

    boolean existsByUsername(String username);

    List<User> findByShopIdAndRole(Long shopId, Role role);

    long countByRole(Role role);

    long countByStatus(UserStatus status);

    @Query("""
            select cast(u.createdAt as LocalDate), count(u)
            from User u
            where u.createdAt >= :from
              and u.createdAt < :to
            group by cast(u.createdAt as LocalDate)
            """)
    List<Object[]> aggregateDailyCount(@Param("from") LocalDateTime from,
                                       @Param("to") LocalDateTime to);

    List<User> findByCreatedAtGreaterThanEqualAndCreatedAtLessThanOrderByCreatedAtAsc(
            LocalDateTime from, LocalDateTime to);

    @Query("""
            select u from User u
            where u.role = :role
              and (:status is null or u.status = :status)
              and (:keyword is null
                   or lower(u.username) like lower(concat('%', :keyword, '%'))
                   or lower(u.nickname) like lower(concat('%', :keyword, '%')))
            order by u.id desc
            """)
    Page<User> searchByRole(@Param("role") Role role,
                            @Param("status") UserStatus status,
                            @Param("keyword") String keyword,
                            Pageable pageable);
}
