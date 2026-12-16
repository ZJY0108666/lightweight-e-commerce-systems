package com.ec.platform.nutrition;

import com.ec.platform.ai.AiRateLimiter;
import com.ec.platform.common.ApiResponse;
import com.ec.platform.common.SecurityUtils;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ai/nutritionist")
@PreAuthorize("hasRole('CONSUMER')")
public class ConsumerNutritionController {

    private final NutritionistService nutritionistService;
    private final AiRateLimiter aiRateLimiter;

    public ConsumerNutritionController(NutritionistService nutritionistService, AiRateLimiter aiRateLimiter) {
        this.nutritionistService = nutritionistService;
        this.aiRateLimiter = aiRateLimiter;
    }

    @PostMapping
    public ApiResponse<NutritionistRecommendationDto> recommend(
            @Valid @RequestBody NutritionistRequest request) {
        aiRateLimiter.checkLimit(SecurityUtils.currentUserId());
        return ApiResponse.ok(nutritionistService.recommend(request));
    }
}
