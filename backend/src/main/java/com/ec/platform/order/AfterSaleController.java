package com.ec.platform.order;

import com.ec.platform.common.ApiResponse;
import com.ec.platform.common.PageResult;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/api")
@PreAuthorize("hasRole('CONSUMER')")
public class AfterSaleController {

    private final AfterSaleService afterSaleService;

    public AfterSaleController(AfterSaleService afterSaleService) {
        this.afterSaleService = afterSaleService;
    }

    @PostMapping("/orders/{orderNo}/after-sales")
    public ApiResponse<AfterSaleDto> apply(@PathVariable String orderNo,
                                           @Valid @RequestBody ApplyAfterSaleRequest request) {
        return ApiResponse.ok(afterSaleService.apply(orderNo, request));
    }

    @GetMapping("/after-sales")
    public ApiResponse<PageResult<AfterSaleDto>> list(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.ok(afterSaleService.listForConsumer(status, keyword, from, to, page, size));
    }

    @GetMapping("/after-sales/{afterSaleNo}")
    public ApiResponse<AfterSaleDto> detail(@PathVariable String afterSaleNo) {
        return ApiResponse.ok(afterSaleService.detailForConsumer(afterSaleNo));
    }

    @GetMapping("/after-sales/by-order/{orderNo}")
    public ApiResponse<AfterSaleDto> byOrder(@PathVariable String orderNo) {
        return ApiResponse.ok(afterSaleService.findByOrderForConsumer(orderNo));
    }

    @PostMapping("/after-sales/{afterSaleNo}/cancel")
    public ApiResponse<AfterSaleDto> cancel(@PathVariable String afterSaleNo) {
        return ApiResponse.ok(afterSaleService.cancel(afterSaleNo));
    }

    @PostMapping("/after-sales/{afterSaleNo}/return-logistics")
    public ApiResponse<AfterSaleDto> returnLogistics(
            @PathVariable String afterSaleNo,
            @Valid @RequestBody ReturnLogisticsRequest request) {
        return ApiResponse.ok(afterSaleService.submitReturnLogistics(afterSaleNo, request));
    }
}
