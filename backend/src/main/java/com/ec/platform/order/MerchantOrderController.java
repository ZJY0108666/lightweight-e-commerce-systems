package com.ec.platform.order;

import com.ec.platform.common.ApiResponse;
import com.ec.platform.common.PageResult;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/merchant/orders")
@PreAuthorize("hasRole('MERCHANT')")
public class MerchantOrderController {

    private final OrderService orderService;

    public MerchantOrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping
    public ApiResponse<PageResult<OrderDto>> list(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(orderService.listForMerchant(status, keyword, from, to, page, size));
    }

    @GetMapping("/{orderNo}")
    public ApiResponse<OrderDto> detail(@PathVariable String orderNo) {
        return ApiResponse.ok(orderService.detailForMerchant(orderNo));
    }

    @PostMapping("/{orderNo}/ship")
    public ApiResponse<OrderDto> ship(@PathVariable String orderNo,
                                      @Valid @RequestBody ShipRequest request) {
        return ApiResponse.ok(orderService.ship(orderNo, request));
    }
}
