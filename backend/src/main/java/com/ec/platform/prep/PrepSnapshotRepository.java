package com.ec.platform.prep;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Optional;

public interface PrepSnapshotRepository extends JpaRepository<PrepSnapshot, Long> {

    Optional<PrepSnapshot> findByShopIdAndPrepDate(Long shopId, LocalDate prepDate);
}
