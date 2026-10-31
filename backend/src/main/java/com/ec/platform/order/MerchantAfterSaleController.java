package com.ec.platform.order;

import com.ec.platform.catalog.SkuDto;
import com.ec.platform.common.ApiResponse;
import com.ec.platform.common.PageResult;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/merchant/after-sales")
@PreAuthorize("hasRole('MERCHANT')")
public class MerchantAfterSaleController {

    private final AfterSaleService afterSaleService;

    public MerchantAfterSaleController(AfterSaleService afterSaleService) {
        this.afterSaleService = afterSaleService;
    }

    @GetMapping
    public ApiResponse<PageResult<AfterSaleDto>> list(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(afterSaleService.listForMerchant(status, keyword, from, to, page, size));
    }

    @GetMapping("/{afterSaleNo}")
    public ApiResponse<AfterSaleDto> detail(@PathVariable String afterSaleNo) {
        return ApiResponse.ok(afterSaleService.detailForMerchant(afterSaleNo));
    }

    @GetMapping("/{afterSaleNo}/exchange-skus")
    public ApiResponse<List<SkuDto>> exchangeSkus(@PathVariable String afterSaleNo) {
        return ApiResponse.ok(afterSaleService.exchangeOptions(afterSaleNo));
    }

    @PostMapping("/{afterSaleNo}/approve")
    public ApiResponse<AfterSaleDto> approve(@PathVariable String afterSaleNo) {
        return ApiResponse.ok(afterSaleService.approve(afterSaleNo));
    }

    @PostMapping("/{afterSaleNo}/reject")
    public ApiResponse<AfterSaleDto> reject(@PathVariable String afterSaleNo,
                                            @Valid @RequestBody RejectAfterSaleRequest request) {
        return ApiResponse.ok(afterSaleService.reject(afterSaleNo, request));
    }

    @PostMapping("/{afterSaleNo}/receive")
    public ApiResponse<AfterSaleDto> receive(@PathVariable String afterSaleNo) {
        return ApiResponse.ok(afterSaleService.receive(afterSaleNo));
    }

    @PostMapping("/{afterSaleNo}/reship")
    public ApiResponse<AfterSaleDto> reship(@PathVariable String afterSaleNo,
                                            @Valid @RequestBody ReshipAfterSaleRequest request) {
        return ApiResponse.ok(afterSaleService.reship(afterSaleNo, request));
    }

    @PostMapping("/{afterSaleNo}/complete-refund")
    public ApiResponse<AfterSaleDto> completeRefund(@PathVariable String afterSaleNo) {
        return ApiResponse.ok(afterSaleService.completeRefund(afterSaleNo));
    }
}
