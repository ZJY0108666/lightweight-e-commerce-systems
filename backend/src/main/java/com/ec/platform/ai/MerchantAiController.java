package com.ec.platform.ai;

import com.ec.platform.common.ApiResponse;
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

    public MerchantAiController(MerchantAiService merchantAiService) {
        this.merchantAiService = merchantAiService;
    }

    @GetMapping("/daily-brief")
    public ApiResponse<AiDailyBriefDto> dailyBrief(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ApiResponse.ok(merchantAiService.dailyBrief(date));
    }

    @PostMapping("/review-reply")
    public ApiResponse<AiReviewReplyDto> reviewReply(@Valid @RequestBody ReviewReplyRequest request) {
        return ApiResponse.ok(merchantAiService.reviewReply(request.reviewId()));
    }

    @GetMapping("/poster")
    public ApiResponse<AiPosterDto> poster(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ApiResponse.ok(merchantAiService.poster(date));
    }
}
