package com.ec.platform.prep;

import com.ec.platform.common.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/merchant")
@PreAuthorize("hasRole('MERCHANT')")
public class MerchantPrepController {

    private final MerchantPrepService merchantPrepService;

    public MerchantPrepController(MerchantPrepService merchantPrepService) {
        this.merchantPrepService = merchantPrepService;
    }

    @GetMapping("/prep")
    public ApiResponse<MerchantPrepSummaryDto> summary(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ApiResponse.ok(merchantPrepService.summary(date));
    }

    @PostMapping("/prep/purchase")
    public ApiResponse<MerchantPrepSummaryDto> savePurchase(
            @Valid @RequestBody SavePurchaseRequest request) {
        return ApiResponse.ok(merchantPrepService.savePurchase(request));
    }

    @PostMapping("/prep/snapshot")
    public ApiResponse<MerchantPrepSummaryDto> lockSnapshot(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ApiResponse.ok(merchantPrepService.lockSnapshot(date));
    }

    @DeleteMapping("/prep/purchase")
    public ApiResponse<MerchantPrepSummaryDto> resetPurchase(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ApiResponse.ok(merchantPrepService.resetPurchase(date));
    }

    @GetMapping("/products/{spuId}/ingredients")
    public ApiResponse<List<IngredientDto>> ingredients(@PathVariable Long spuId) {
        return ApiResponse.ok(merchantPrepService.ingredients(spuId));
    }

    @PutMapping("/products/{spuId}/ingredients")
    public ApiResponse<List<IngredientDto>> saveIngredients(
            @PathVariable Long spuId,
            @Valid @RequestBody SaveIngredientsRequest request) {
        return ApiResponse.ok(merchantPrepService.saveIngredients(spuId, request));
    }
}
