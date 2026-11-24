package com.ec.platform.nutrition;

import com.ec.platform.common.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/nutrition-plan")
@PreAuthorize("hasRole('CONSUMER')")
public class NutritionPlanController {

    private final NutritionPlanService nutritionPlanService;

    public NutritionPlanController(NutritionPlanService nutritionPlanService) {
        this.nutritionPlanService = nutritionPlanService;
    }

    @GetMapping
    public ApiResponse<NutritionPlanDto> plan(
            @RequestParam Long shopId,
            @RequestParam(required = false) String goal,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate) {
        return ApiResponse.ok(nutritionPlanService.plan(shopId, goal, startDate));
    }

    @PostMapping("/subscribe")
    public ApiResponse<PlanSubscribeResultDto> subscribe(
            @Valid @RequestBody PlanSubscribeRequest request) {
        return ApiResponse.ok(nutritionPlanService.subscribe(request));
    }
}
