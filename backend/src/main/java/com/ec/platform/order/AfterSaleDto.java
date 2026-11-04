package com.ec.platform.order;

import com.ec.platform.state.AfterSaleStatus;
import com.ec.platform.state.OrderStatus;

import java.time.LocalDateTime;
import java.util.List;

public record AfterSaleDto(
        String afterSaleNo,
        String orderNo,
        AfterSaleType type,
        String typeLabel,
        AfterSaleStatus status,
        String statusLabel,
        String reason,
        long refundAmountCents,
        OrderStatus preOrderStatus,
        String receiver,
        String phone,
        String addressLine,
        String returnAddress,
        String returnLogisticsCompany,
        String returnLogisticsNo,
        Long exchangeSkuId,
        String exchangeSkuName,
        Integer exchangeQuantity,
        String reshipLogisticsCompany,
        String reshipLogisticsNo,
        String rejectReason,
        LocalDateTime createdAt,
        LocalDateTime reviewedAt,
        LocalDateTime returnShippedAt,
        LocalDateTime receivedAt,
        LocalDateTime completedAt,
        LocalDateTime closedAt,
        LocalDateTime reviewDeadline,
        LocalDateTime returnDeadline,
        LocalDateTime receiptDeadline,
        LocalDateTime reshipRemindAt,
        List<OrderItemDto> items,
        Long shopId,
        String shopName
) {
}
