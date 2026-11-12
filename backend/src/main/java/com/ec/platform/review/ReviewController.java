package com.ec.platform.review;

import com.ec.platform.common.ApiResponse;
import com.ec.platform.common.PageResult;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class ReviewController {

    private final ReviewService reviewService;

    public ReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @GetMapping("/products/{spuId}/reviews")
    public ApiResponse<ProductReviewsDto> productReviews(
            @PathVariable Long spuId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "5") int size) {
        return ApiResponse.ok(reviewService.productReviews(spuId, page, size));
    }

    @GetMapping("/shops/{shopId}/products/{spuId}/reviews")
    public ApiResponse<ProductReviewsDto> productReviewsByShop(
            @PathVariable Long shopId,
            @PathVariable Long spuId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "5") int size) {
        return ApiResponse.ok(reviewService.productReviews(shopId, spuId, page, size));
    }

    @PostMapping("/orders/{orderNo}/reviews")
    @PreAuthorize("hasRole('CONSUMER')")
    public ApiResponse<ReviewDto> submit(@PathVariable String orderNo,
                                         @Valid @RequestBody SubmitReviewRequest request) {
        return ApiResponse.ok(reviewService.submit(orderNo, request));
    }

    @GetMapping("/orders/{orderNo}/reviews")
    @PreAuthorize("hasRole('CONSUMER')")
    public ApiResponse<List<ReviewDto>> listForOrder(@PathVariable String orderNo) {
        return ApiResponse.ok(reviewService.listForOrder(orderNo));
    }

    @GetMapping("/reviews/mine")
    @PreAuthorize("hasRole('CONSUMER')")
    public ApiResponse<PageResult<ReviewDto>> mine(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.ok(reviewService.myReviews(page, size));
    }

    @PostMapping("/reviews/{reviewId}/report")
    @PreAuthorize("hasRole('CONSUMER')")
    public ApiResponse<ReviewDto> report(@PathVariable Long reviewId,
                                         @Valid @RequestBody ReportReviewRequest request) {
        return ApiResponse.ok(reviewService.report(reviewId, request));
    }

    @PostMapping("/reviews/images")
    @PreAuthorize("hasRole('CONSUMER')")
    public ApiResponse<Map<String, String>> uploadImage(@RequestParam("file") MultipartFile file) {
        return ApiResponse.ok(Map.of("url", reviewService.uploadImage(file)));
    }
}
