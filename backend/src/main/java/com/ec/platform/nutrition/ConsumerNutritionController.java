package com.ec.platform.nutrition;

import com.ec.platform.common.ApiResponse;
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

    public ConsumerNutritionController(NutritionistService nutritionistService) {
        this.nutritionistService = nutritionistService;
    }

    @PostMapping
    public ApiResponse<NutritionistRecommendationDto> recommend(
            @Valid @RequestBody NutritionistRequest request) {
        return ApiResponse.ok(nutritionistService.recommend(request));
    }
}
