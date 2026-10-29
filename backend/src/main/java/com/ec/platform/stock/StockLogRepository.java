package com.ec.platform.stock;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StockLogRepository extends JpaRepository<StockLog, Long> {

    Page<StockLog> findByShopIdOrderByCreatedAtDesc(Long shopId, Pageable pageable);
}
