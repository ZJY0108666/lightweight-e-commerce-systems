package com.ec.platform.catalog;

import com.ec.platform.common.ApiResponse;
import com.ec.platform.common.PageResult;
import com.ec.platform.stock.StockLogDto;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/merchant/inventory")
@PreAuthorize("hasRole('MERCHANT')")
public class MerchantInventoryController {

    private final MerchantInventoryService merchantInventoryService;

    public MerchantInventoryController(MerchantInventoryService merchantInventoryService) {
        this.merchantInventoryService = merchantInventoryService;
    }

    @GetMapping
    public ApiResponse<PageResult<MerchantInventoryDto>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String stockState,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(merchantInventoryService.list(keyword, stockState, page, size));
    }

    @PostMapping("/{skuId}/stock")
    public ApiResponse<MerchantInventoryDto> adjust(@PathVariable Long skuId,
                                                    @Valid @RequestBody UpdateStockRequest request) {
        return ApiResponse.ok(merchantInventoryService.adjustStock(skuId, request));
    }

    @GetMapping("/logs")
    public ApiResponse<PageResult<StockLogDto>> logs(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(merchantInventoryService.logs(page, size));
    }
}
