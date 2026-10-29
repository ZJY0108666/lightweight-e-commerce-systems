package com.ec.platform.admin;

import com.ec.platform.common.ApiResponse;
import com.ec.platform.common.PageResult;
import com.ec.platform.order.AfterSaleDto;
import com.ec.platform.order.OrderDto;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminQueryController {

    private final AdminQueryService adminQueryService;

    public AdminQueryController(AdminQueryService adminQueryService) {
        this.adminQueryService = adminQueryService;
    }

    @GetMapping("/orders")
    public ApiResponse<PageResult<OrderDto>> orders(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.ok(adminQueryService.listOrders(status, keyword, page, size));
    }

    @GetMapping("/orders/{orderNo}")
    public ApiResponse<OrderDto> order(@PathVariable String orderNo) {
        return ApiResponse.ok(adminQueryService.getOrder(orderNo));
    }

    @GetMapping("/after-sales")
    public ApiResponse<PageResult<AfterSaleDto>> afterSales(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.ok(adminQueryService.listAfterSales(status, keyword, page, size));
    }

    @GetMapping("/after-sales/{afterSaleNo}")
    public ApiResponse<AfterSaleDto> afterSale(@PathVariable String afterSaleNo) {
        return ApiResponse.ok(adminQueryService.getAfterSale(afterSaleNo));
    }
}
