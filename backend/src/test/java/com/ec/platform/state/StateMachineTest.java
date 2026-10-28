package com.ec.platform.state;

import com.ec.platform.common.BusinessException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class StateMachineTest {

    @Test
    void orderStateMachineOnlyAllowsConfiguredTransitions() {
        for (OrderStatus from : OrderStatus.values()) {
            for (OrderStatus to : OrderStatus.values()) {
                boolean allowed = OrderStateMachine.canTransition(from, to);
                String message = from + " -> " + to;
                if (allowed) {
                    assertDoesNotThrow(() -> OrderStateMachine.assertTransition(from, to), message);
                } else {
                    assertThrows(BusinessException.class,
                            () -> OrderStateMachine.assertTransition(from, to), message);
                }
            }
        }
    }

    @Test
    void orderBusinessRules() {
        assertTrue(OrderStateMachine.canTransition(OrderStatus.PENDING_PAYMENT, OrderStatus.PENDING_SHIPMENT));
        assertTrue(OrderStateMachine.canTransition(OrderStatus.PENDING_PAYMENT, OrderStatus.CANCELLED));
        assertTrue(OrderStateMachine.canTransition(OrderStatus.PENDING_SHIPMENT, OrderStatus.AFTER_SALE));
        assertFalse(OrderStateMachine.canTransition(OrderStatus.PENDING_RECEIPT, OrderStatus.AFTER_SALE),
                "待收货期间不开放售后");
        assertTrue(OrderStateMachine.canTransition(OrderStatus.COMPLETED, OrderStatus.AFTER_SALE));
        assertTrue(OrderStateMachine.canTransition(OrderStatus.AFTER_SALE, OrderStatus.COMPLETED));
    }

    @Test
    void orderTerminalStatesHaveNoExit() {
        assertTrue(OrderStateMachine.isTerminal(OrderStatus.REFUNDED));
        assertTrue(OrderStateMachine.isTerminal(OrderStatus.CANCELLED));
        assertFalse(OrderStateMachine.isTerminal(OrderStatus.AFTER_SALE));
    }

    @Test
    void afterSaleStateMachineOnlyAllowsConfiguredTransitions() {
        for (AfterSaleStatus from : AfterSaleStatus.values()) {
            for (AfterSaleStatus to : AfterSaleStatus.values()) {
                boolean allowed = AfterSaleStateMachine.canTransition(from, to);
                String message = from + " -> " + to;
                if (allowed) {
                    assertDoesNotThrow(() -> AfterSaleStateMachine.assertTransition(from, to), message);
                } else {
                    assertThrows(BusinessException.class,
                            () -> AfterSaleStateMachine.assertTransition(from, to), message);
                }
            }
        }
    }

    @Test
    void afterSaleBusinessRules() {
        assertTrue(AfterSaleStateMachine.canTransition(
                AfterSaleStatus.PENDING_MERCHANT_REVIEW, AfterSaleStatus.REFUNDING));
        assertTrue(AfterSaleStateMachine.canTransition(
                AfterSaleStatus.PENDING_MERCHANT_REVIEW, AfterSaleStatus.PENDING_BUYER_RETURN));
        assertFalse(AfterSaleStateMachine.canTransition(
                AfterSaleStatus.PENDING_MERCHANT_REVIEW, AfterSaleStatus.COMPLETED),
                "仅退款必须经过退款中，不能直接完成");
        assertTrue(AfterSaleStateMachine.canTransition(
                AfterSaleStatus.PENDING_MERCHANT_RECEIPT, AfterSaleStatus.PENDING_RESHIP));
    }

    @Test
    void afterSaleTerminalStatesHaveNoExit() {
        assertTrue(AfterSaleStateMachine.isTerminal(AfterSaleStatus.COMPLETED));
        assertTrue(AfterSaleStateMachine.isTerminal(AfterSaleStatus.REJECTED));
        assertTrue(AfterSaleStateMachine.isTerminal(AfterSaleStatus.CLOSED));
        assertFalse(AfterSaleStateMachine.isTerminal(AfterSaleStatus.REFUNDING));
    }
}
