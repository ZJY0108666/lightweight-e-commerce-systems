package com.ec.platform.state;

import com.ec.platform.common.BusinessException;

import java.util.Map;
import java.util.Set;

/**
 * 订单状态流转的唯一入口。业务代码只能通过这里判断/校验状态变化。
 */
public final class OrderStateMachine {

    private static final Map<OrderStatus, Set<OrderStatus>> ALLOWED = Map.of(
            OrderStatus.PENDING_PAYMENT, Set.of(OrderStatus.PENDING_SHIPMENT, OrderStatus.CANCELLED),
            OrderStatus.PENDING_SHIPMENT, Set.of(OrderStatus.PENDING_RECEIPT, OrderStatus.AFTER_SALE,
                    OrderStatus.COMPLETED),
            OrderStatus.PENDING_RECEIPT, Set.of(OrderStatus.COMPLETED),
            OrderStatus.COMPLETED, Set.of(OrderStatus.AFTER_SALE),
            OrderStatus.AFTER_SALE, Set.of(OrderStatus.REFUNDED, OrderStatus.PENDING_SHIPMENT, OrderStatus.COMPLETED),
            OrderStatus.REFUNDED, Set.of(),
            OrderStatus.CANCELLED, Set.of()
    );

    private OrderStateMachine() {
    }

    public static Set<OrderStatus> allowedFrom(OrderStatus from) {
        return ALLOWED.getOrDefault(from, Set.of());
    }

    public static boolean canTransition(OrderStatus from, OrderStatus to) {
        return from != null && to != null && allowedFrom(from).contains(to);
    }

    public static void assertTransition(OrderStatus from, OrderStatus to) {
        if (!canTransition(from, to)) {
            throw new BusinessException("非法订单状态流转：" + label(from) + " → " + label(to));
        }
    }

    public static boolean isTerminal(OrderStatus status) {
        return allowedFrom(status).isEmpty();
    }

    private static String label(OrderStatus status) {
        return status == null ? "空" : status.getLabel();
    }
}
