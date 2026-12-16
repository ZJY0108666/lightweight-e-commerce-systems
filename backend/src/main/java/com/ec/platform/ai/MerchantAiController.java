package com.ec.platform.ai;

import com.ec.platform.common.ApiResponse;
import com.ec.platform.common.SecurityUtils;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/merchant/ai")
@PreAuthorize("hasRole('MERCHANT')")
public class MerchantAiController {

    private final MerchantAiService merchantAiService;
    private final AiRateLimiter aiRateLimiter;

    public MerchantAiController(MerchantAiService merchantAiService, AiRateLimiter aiRateLimiter) {
        this.merchantAiService = merchantAiService;
        this.aiRateLimiter = aiRateLimiter;
    }

    @GetMapping("/daily-brief")
    public ApiResponse<AiDailyBriefDto> dailyBrief(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        aiRateLimiter.checkLimit(SecurityUtils.currentUserId());
        return ApiResponse.ok(merchantAiService.dailyBrief(date));
    }

    @PostMapping("/review-reply")
    public ApiResponse<AiReviewReplyDto> reviewReply(@Valid @RequestBody ReviewReplyRequest request) {
        aiRateLimiter.checkLimit(SecurityUtils.currentUserId());
        return ApiResponse.ok(merchantAiService.reviewReply(request.reviewId()));
    }

    @GetMapping("/poster")
    public ApiResponse<AiPosterDto> poster(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        aiRateLimiter.checkLimit(SecurityUtils.currentUserId());
        return ApiResponse.ok(merchantAiService.poster(date));
    }
}
