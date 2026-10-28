package com.ec.platform.order;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
@Slf4j
public class AfterSaleTimeoutJob {

    private final AfterSaleService afterSaleService;

    @Scheduled(fixedDelayString = "${ec.order.timeout-scan-ms:30000}")
    public void scan() {
        LocalDateTime now = LocalDateTime.now();
        int approved = afterSaleService.autoApproveExpired(now);
        int closed = afterSaleService.closeExpiredReturns(now);
        int received = afterSaleService.autoConfirmExpiredReceipts(now);
        int reminded = afterSaleService.remindExpiredReships(now);
        if (approved > 0 || closed > 0 || received > 0 || reminded > 0) {
            log.info("售后超时扫描：自动同意 {}，关闭退货 {}，自动确认收货 {}，补发提醒 {}",
                    approved, closed, received, reminded);
        }
    }
}
