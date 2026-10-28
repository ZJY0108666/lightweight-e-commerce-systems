package com.ec.platform.web;

import com.ec.platform.common.ApiResponse;
import com.ec.platform.order.OrderService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 演示工具：管理员手动触发超时扫描，避免课堂上等待 2 分钟。
 */
@RestController
@RequestMapping("/api/demo")
@PreAuthorize("hasRole('ADMIN')")
public class DemoController {

    private final OrderService orderService;

    public DemoController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping("/timeouts/run")
    public ApiResponse<Map<String, Integer>> runTimeouts() {
        LocalDateTime now = LocalDateTime.now();
        int cancelled = orderService.cancelExpiredOrders(now);
        int completed = orderService.autoConfirmExpiredOrders(now);
        return ApiResponse.ok(Map.of(
                "cancelled", cancelled,
                "completed", completed
        ));
    }
}
