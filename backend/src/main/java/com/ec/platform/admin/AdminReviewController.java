package com.ec.platform.admin;

import com.ec.platform.common.ApiResponse;
import com.ec.platform.common.PageResult;
import com.ec.platform.review.HandleReportRequest;
import com.ec.platform.review.HideReviewRequest;
import com.ec.platform.review.ReportDto;
import com.ec.platform.review.ReviewDto;
import com.ec.platform.review.ReviewService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminReviewController {

    private final ReviewService reviewService;

    public AdminReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @GetMapping("/reviews")
    public ApiResponse<PageResult<ReviewDto>> reviews(
            @RequestParam(required = false) Boolean hidden,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.ok(reviewService.listForAdmin(hidden, keyword, page, size));
    }

    @PostMapping("/reviews/{reviewId}/hide")
    public ApiResponse<ReviewDto> hide(@PathVariable Long reviewId,
                                       @Valid @RequestBody HideReviewRequest request) {
        return ApiResponse.ok(reviewService.hideReview(reviewId, request));
    }

    @GetMapping("/reports")
    public ApiResponse<PageResult<ReportDto>> reports(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.ok(reviewService.listReports(status, page, size));
    }

    @PostMapping("/reports/{reportId}/handle")
    public ApiResponse<ReportDto> handle(@PathVariable Long reportId,
                                         @Valid @RequestBody HandleReportRequest request) {
        return ApiResponse.ok(reviewService.handleReport(reportId, request));
    }
}
