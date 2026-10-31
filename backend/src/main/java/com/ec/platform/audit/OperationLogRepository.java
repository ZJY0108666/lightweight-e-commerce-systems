package com.ec.platform.audit;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;

public interface OperationLogRepository extends JpaRepository<OperationLog, Long> {

    @Query("""
            select l from OperationLog l
            where (:action is null or l.action = :action)
              and (:from is null or l.createdAt >= :from)
              and (:to is null or l.createdAt < :to)
            order by l.createdAt desc
            """)
    Page<OperationLog> search(@Param("action") String action,
                              @Param("from") LocalDateTime from,
                              @Param("to") LocalDateTime to,
                              Pageable pageable);
}
