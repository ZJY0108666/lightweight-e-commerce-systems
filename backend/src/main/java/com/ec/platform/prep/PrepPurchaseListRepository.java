package com.ec.platform.prep;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Optional;

public interface PrepPurchaseListRepository extends JpaRepository<PrepPurchaseList, Long> {

    Optional<PrepPurchaseList> findByShopIdAndPrepDate(Long shopId, LocalDate prepDate);
}
