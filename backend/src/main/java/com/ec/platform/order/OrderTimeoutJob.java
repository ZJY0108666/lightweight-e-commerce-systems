package com.ec.platform.order;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
@Slf4j
public class OrderTimeoutJob {

    private final OrderService orderService;

    @Scheduled(fixedDelayString = "${ec.order.timeout-scan-ms:30000}")
    public void scan() {
        LocalDateTime now = LocalDateTime.now();
        log.debug("订单超时扫描开始：{}", now);
        int cancelled = 0;
        int completed = 0;
        try {
            cancelled = orderService.cancelExpiredOrders(now);
        } catch (Exception ex) {
            log.error("订单超时取消任务异常", ex);
        }
        try {
            completed = orderService.autoConfirmExpiredOrders(now);
        } catch (Exception ex) {
            log.error("订单超时自动确认任务异常", ex);
        }
        if (cancelled > 0 || completed > 0) {
            log.info("订单超时扫描：取消未支付 {} 笔，自动确认收货 {} 笔", cancelled, completed);
        } else {
            log.debug("订单超时扫描结束：本次无超时订单");
        }
    }
}
