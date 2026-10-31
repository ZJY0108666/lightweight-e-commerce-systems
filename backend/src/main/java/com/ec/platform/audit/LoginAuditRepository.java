package com.ec.platform.audit;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;

public interface LoginAuditRepository extends JpaRepository<LoginAudit, Long> {

    @Query("""
            select a from LoginAudit a
            where (:username is null or lower(a.username) like lower(concat('%', :username, '%')))
              and (:success is null or a.success = :success)
              and (:from is null or a.createdAt >= :from)
              and (:to is null or a.createdAt < :to)
            order by a.createdAt desc
            """)
    Page<LoginAudit> search(@Param("username") String username,
                            @Param("success") Boolean success,
                            @Param("from") LocalDateTime from,
                            @Param("to") LocalDateTime to,
                            Pageable pageable);
}
