package com.ec.platform.order;

import com.ec.platform.common.ApiResponse;
import com.ec.platform.common.PageResult;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/orders")
@PreAuthorize("hasRole('CONSUMER')")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    public ApiResponse<OrderDto> create(@Valid @RequestBody CreateOrderRequest request) {
        return ApiResponse.ok(orderService.create(request));
    }

    @GetMapping
    public ApiResponse<PageResult<OrderDto>> list(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.ok(orderService.listForConsumer(status, page, size));
    }

    @GetMapping("/{orderNo}")
    public ApiResponse<OrderDto> detail(@PathVariable String orderNo) {
        return ApiResponse.ok(orderService.detailForConsumer(orderNo));
    }

    @PostMapping("/{orderNo}/cancel")
    public ApiResponse<OrderDto> cancel(@PathVariable String orderNo) {
        return ApiResponse.ok(orderService.cancel(orderNo));
    }

    @PostMapping("/{orderNo}/pay")
    public ApiResponse<OrderDto> pay(@PathVariable String orderNo,
                                     @Valid @RequestBody PayRequest request) {
        return ApiResponse.ok(orderService.pay(orderNo, request));
    }

    @PostMapping("/{orderNo}/confirm")
    public ApiResponse<OrderDto> confirm(@PathVariable String orderNo) {
        return ApiResponse.ok(orderService.confirm(orderNo));
    }
}
