package com.ec.platform.review;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ReviewReportRepository extends JpaRepository<ReviewReport, Long> {

    Optional<ReviewReport> findByReviewIdAndReporterId(Long reviewId, Long reporterId);

    long countByReviewIdAndStatus(Long reviewId, ReviewReportStatus status);

    List<ReviewReport> findByReviewIdAndStatus(Long reviewId, ReviewReportStatus status);

    Page<ReviewReport> findByStatusOrderByCreatedAtDesc(ReviewReportStatus status, Pageable pageable);

    Page<ReviewReport> findAllByOrderByCreatedAtDesc(Pageable pageable);

    long countByStatus(ReviewReportStatus status);
}
