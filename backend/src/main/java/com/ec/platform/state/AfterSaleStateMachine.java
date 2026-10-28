package com.ec.platform.state;

import com.ec.platform.common.BusinessException;

import java.util.Map;
import java.util.Set;

/**
 * 售后单状态流转的唯一入口。
 */
public final class AfterSaleStateMachine {

    private static final Map<AfterSaleStatus, Set<AfterSaleStatus>> ALLOWED = Map.of(
            AfterSaleStatus.PENDING_MERCHANT_REVIEW, Set.of(
                    AfterSaleStatus.PENDING_BUYER_RETURN,
                    AfterSaleStatus.REFUNDING,
                    AfterSaleStatus.REJECTED,
                    AfterSaleStatus.CLOSED),
            AfterSaleStatus.PENDING_BUYER_RETURN, Set.of(
                    AfterSaleStatus.PENDING_MERCHANT_RECEIPT,
                    AfterSaleStatus.CLOSED),
            AfterSaleStatus.PENDING_MERCHANT_RECEIPT, Set.of(
                    AfterSaleStatus.REFUNDING,
                    AfterSaleStatus.PENDING_RESHIP),
            AfterSaleStatus.PENDING_RESHIP, Set.of(AfterSaleStatus.COMPLETED),
            AfterSaleStatus.REFUNDING, Set.of(AfterSaleStatus.COMPLETED),
            AfterSaleStatus.COMPLETED, Set.of(),
            AfterSaleStatus.REJECTED, Set.of(),
            AfterSaleStatus.CLOSED, Set.of()
    );

    private AfterSaleStateMachine() {
    }

    public static Set<AfterSaleStatus> allowedFrom(AfterSaleStatus from) {
        return ALLOWED.getOrDefault(from, Set.of());
    }

    public static boolean canTransition(AfterSaleStatus from, AfterSaleStatus to) {
        return from != null && to != null && allowedFrom(from).contains(to);
    }

    public static void assertTransition(AfterSaleStatus from, AfterSaleStatus to) {
        if (!canTransition(from, to)) {
            throw new BusinessException("非法售后状态流转：" + label(from) + " → " + label(to));
        }
    }

    public static boolean isTerminal(AfterSaleStatus status) {
        return allowedFrom(status).isEmpty();
    }

    private static String label(AfterSaleStatus status) {
        return status == null ? "空" : status.getLabel();
    }
}
