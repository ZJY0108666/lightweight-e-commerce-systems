package com.ec.platform.m4;

import com.ec.platform.m3.M3TestSupport;
import com.ec.platform.order.OrderRepository;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class M4IdempotencyIntegrationTest extends M3TestSupport {

    @Autowired
    private OrderRepository orderRepository;

    @Test
    void duplicateCreateOrderReturnsSameOrderAndDoesNotDuplicate() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        long addressId = addressId(consumer);
        long skuId = mainSkuId();
        String requestId = "m4-idem-order-" + System.nanoTime();
        Map<String, Object> payload = Map.of(
                "addressId", addressId,
                "items", List.of(Map.of("skuId", skuId, "quantity", 1)),
                "clientRequestId", requestId
        );
        String first = postOk("/api/orders", payload, consumer)
                .path("data").path("orderNo").asText();
        String second = postOk("/api/orders", payload, consumer)
                .path("data").path("orderNo").asText();
        assertEquals(first, second, "同一 clientRequestId 必须返回同一订单");
        assertEquals(1, getJson("/api/orders?size=50", consumer)
                .path("data").path("total").asLong());
        assertTrue(orderRepository.findByUserIdAndClientRequestId(1L, requestId).isPresent(),
                "数据库只应有一笔订单");
    }

    @Test
    void duplicatePaymentDeductsStockOnlyOnce() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        long addressId = addressId(consumer);
        long skuId = mainSkuId();
        int before = stock(skuId);
        String orderNo = postOk("/api/orders", Map.of(
                "addressId", addressId,
                "items", List.of(Map.of("skuId", skuId, "quantity", 1)),
                "clientRequestId", "m4-idem-pay-" + System.nanoTime()
        ), consumer).path("data").path("orderNo").asText();

        JsonNode firstPay = postOk("/api/orders/" + orderNo + "/pay",
                Map.of("result", "SUCCESS"), consumer).path("data");
        JsonNode secondPay = postOk("/api/orders/" + orderNo + "/pay",
                Map.of("result", "SUCCESS"), consumer).path("data");
        assertEquals("PENDING_SHIPMENT", firstPay.path("status").asText());
        assertEquals("PENDING_SHIPMENT", secondPay.path("status").asText());
        assertEquals(before - 1, stock(skuId), "重复支付不能重复扣库存");
    }

    @Test
    void failedPaymentDoesNotDeductAndRetryCanSucceed() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        long addressId = addressId(consumer);
        long skuId = mainSkuId();
        int before = stock(skuId);
        String orderNo = postOk("/api/orders", Map.of(
                "addressId", addressId,
                "items", List.of(Map.of("skuId", skuId, "quantity", 1)),
                "clientRequestId", "m4-idem-fail-" + System.nanoTime()
        ), consumer).path("data").path("orderNo").asText();

        JsonNode failed = postOk("/api/orders/" + orderNo + "/pay",
                Map.of("result", "FAILURE"), consumer).path("data");
        assertEquals("PENDING_PAYMENT", failed.path("status").asText());
        assertEquals(before, stock(skuId), "支付失败不能扣库存");
        JsonNode retried = postOk("/api/orders/" + orderNo + "/pay",
                Map.of("result", "SUCCESS"), consumer).path("data");
        assertEquals("PENDING_SHIPMENT", retried.path("status").asText());
        assertEquals(before - 1, stock(skuId), "重试成功只扣一次库存");
    }

    @Test
    void duplicateAfterSaleReviewReplyAndReportAreRejected() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant = login("merchant", "Merchant@123");
        long addressId = addressId(consumer);
        long skuId = mainSkuId();

        String saleOrder = completeOrder(consumer, merchant, addressId, skuId, "idem-sale");
        postOk("/api/orders/" + saleOrder + "/after-sales",
                Map.of("type", "ONLY_REFUND", "reason", "重复售后测试"), consumer);
        assertEquals(400, postJson("/api/orders/" + saleOrder + "/after-sales",
                Map.of("type", "ONLY_REFUND", "reason", "重复售后测试"), consumer)
                .getResponse().getStatus());

        String reviewOrder = completeOrder(consumer, merchant, addressId, skuId, "idem-review");
        long itemId = firstOrderItemId(consumer, reviewOrder);
        long reviewId = submitReview(consumer, reviewOrder, itemId, 5, "幂等测试评价")
                .path("id").asLong();
        assertEquals(400, postJson("/api/orders/" + reviewOrder + "/reviews",
                Map.of("orderItemId", itemId, "rating", 4, "content", "重复评价"), consumer)
                .getResponse().getStatus());
        postOk("/api/merchant/reviews/" + reviewId + "/reply",
                Map.of("content", "第一次回复"), merchant);
        assertEquals(400, postJson("/api/merchant/reviews/" + reviewId + "/reply",
                Map.of("content", "第二次回复"), merchant).getResponse().getStatus());

        Registered reporter = register("m4idem" + System.nanoTime() % 100000);
        postOk("/api/reviews/" + reviewId + "/report",
                Map.of("reason", "第一次举报"), reporter.session());
        assertEquals(400, postJson("/api/reviews/" + reviewId + "/report",
                Map.of("reason", "第二次举报"), reporter.session()).getResponse().getStatus());
    }
}
