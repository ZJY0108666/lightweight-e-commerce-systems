package com.ec.platform.review;

import com.ec.platform.common.ApiResponse;
import com.ec.platform.common.PageResult;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/merchant/reviews")
@PreAuthorize("hasRole('MERCHANT')")
public class MerchantReviewController {

    private final ReviewService reviewService;

    public MerchantReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @GetMapping
    public ApiResponse<PageResult<ReviewDto>> list(
            @RequestParam(required = false) String replyStatus,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.ok(reviewService.listForMerchant(replyStatus, keyword, page, size));
    }

    @PostMapping("/{reviewId}/reply")
    public ApiResponse<ReviewDto> reply(@PathVariable Long reviewId,
                                        @Valid @RequestBody ReplyReviewRequest request) {
        return ApiResponse.ok(reviewService.reply(reviewId, request));
    }
}
