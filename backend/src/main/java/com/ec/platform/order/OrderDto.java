package com.ec.platform.order;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record OrderDto(
        String orderNo,
        String status,
        String statusLabel,
        String fulfillmentType,
        String fulfillmentLabel,
        String pickupSlot,
        LocalDate pickupDate,
        String pickupCode,
        LocalDateTime pickedUpAt,
        long totalCents,
        String receiver,
        String phone,
        String addressLine,
        String logisticsCompany,
        String logisticsNo,
        LocalDateTime createdAt,
        LocalDateTime paidAt,
        LocalDateTime shippedAt,
        LocalDateTime completedAt,
        LocalDateTime cancelDeadline,
        LocalDateTime autoConfirmDeadline,
        List<OrderItemDto> items,
        LocalDateTime reviewDeadline,
        Long userId,
        Long shopId,
        String shopName
) {
}
