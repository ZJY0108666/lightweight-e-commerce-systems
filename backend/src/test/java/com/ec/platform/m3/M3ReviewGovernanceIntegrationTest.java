package com.ec.platform.m3;

import com.ec.platform.order.AfterSale;
import com.ec.platform.order.AfterSaleRepository;
import com.ec.platform.order.Order;
import com.ec.platform.order.OrderRepository;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class M3ReviewGovernanceIntegrationTest extends M3TestSupport {

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private AfterSaleRepository afterSaleRepository;

    @Test
    void reviewReplyAndAdminHideFlow() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant = login("merchant", "Merchant@123");
        MockHttpSession admin = login("admin", "Admin@123");
        String orderNo = completeOrder(consumer, merchant, addressId(consumer), mainSkuId(), "review");
        long itemId = firstOrderItemId(consumer, orderNo);

        JsonNode orderDetail = getJson("/api/orders/" + orderNo, consumer).path("data");
        assertFalse(orderDetail.path("reviewDeadline").isNull());
        assertFalse(orderDetail.path("items").get(0).path("reviewed").asBoolean());

        JsonNode review = submitReview(consumer, orderNo, itemId, 5, "份量足，味道很好");
        long reviewId = review.path("id").asLong();
        assertEquals(5, review.path("rating").asInt());
        assertTrue(review.path("reply").isNull());

        MvcResultAssertions.assertBadRequest(postJson("/api/orders/" + orderNo + "/reviews",
                Map.of("orderItemId", itemId, "rating", 4, "content", "重复评价"), consumer));

        JsonNode publicReviews = getJson("/api/products/" + PRODUCT_ID + "/reviews", null).path("data");
        assertEquals(1, publicReviews.path("total").asLong());
        assertEquals(5.0, publicReviews.path("averageRating").asDouble(), 0.001);
        assertEquals(reviewId, publicReviews.path("items").get(0).path("id").asLong());
        assertTrue(publicReviews.path("items").get(0).path("reply").isNull());

        JsonNode merchantReviews = getJson("/api/merchant/reviews?replyStatus=UNREPLIED", merchant).path("data");
        assertEquals(1, merchantReviews.path("total").asLong());
        assertEquals(reviewId, merchantReviews.path("items").get(0).path("id").asLong());

        JsonNode replied = postOk("/api/merchant/reviews/" + reviewId + "/reply",
                Map.of("content", "谢谢支持，欢迎再次光临"), merchant).path("data");
        assertEquals("谢谢支持，欢迎再次光临", replied.path("reply").path("content").asText());
        MvcResultAssertions.assertBadRequest(postJson("/api/merchant/reviews/" + reviewId + "/reply",
                Map.of("content", "重复回复"), merchant));

        JsonNode publicAfterReply = getJson("/api/products/" + PRODUCT_ID + "/reviews", null)
                .path("data").path("items").get(0);
        assertEquals("谢谢支持，欢迎再次光临", publicAfterReply.path("reply").path("content").asText());

        JsonNode myReviews = getJson("/api/orders/" + orderNo + "/reviews", consumer).path("data");
        assertEquals(1, myReviews.size());
        assertFalse(myReviews.get(0).path("reply").isNull());

        JsonNode hidden = postOk("/api/admin/reviews/" + reviewId + "/hide",
                Map.of("reason", "评价内容不符合社区规范"), admin).path("data");
        assertTrue(hidden.path("hidden").asBoolean());
        assertEquals("评价内容不符合社区规范", hidden.path("hiddenReason").asText());

        JsonNode publicAfterHide = getJson("/api/products/" + PRODUCT_ID + "/reviews", null).path("data");
        assertEquals(0, publicAfterHide.path("total").asLong());
        assertEquals(0.0, publicAfterHide.path("averageRating").asDouble(), 0.001);

        JsonNode product = getJson("/api/products/" + PRODUCT_ID, null).path("data");
        assertEquals(0, product.path("reviewCount").asLong());
        assertEquals(0.0, product.path("averageRating").asDouble(), 0.001);

        JsonNode hiddenList = getJson("/api/admin/reviews?hidden=true", admin).path("data");
        assertTrue(hiddenList.path("total").asLong() >= 1);
        JsonNode ownHidden = getJson("/api/orders/" + orderNo + "/reviews", consumer)
                .path("data").get(0);
        assertTrue(ownHidden.path("hidden").asBoolean());

        MvcResultAssertions.assertBadRequest(postJson("/api/admin/reviews/" + reviewId + "/hide",
                Map.of("reason", "重复隐藏"), admin));
    }

    @Test
    void reportCanHideOrRejectAndNotifyReporter() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant = login("merchant", "Merchant@123");
        MockHttpSession admin = login("admin", "Admin@123");
        Registered reporter = register("reporter01");

        String orderNo = completeOrder(consumer, merchant, addressId(consumer), mainSkuId(), "report");
        long itemId = firstOrderItemId(consumer, orderNo);
        long reviewId = submitReview(consumer, orderNo, itemId, 2, "不太满意").path("id").asLong();

        MvcResultAssertions.assertBadRequest(postJson("/api/reviews/" + reviewId + "/report",
                Map.of("reason", "自己举报自己"), consumer));

        JsonNode reported = postOk("/api/reviews/" + reviewId + "/report",
                Map.of("reason", "疑似广告内容"), reporter.session()).path("data");
        assertTrue(reported.path("reportedByMe").asBoolean());
        assertEquals("PENDING", reported.path("myReportStatus").asText());

        MvcResultAssertions.assertBadRequest(postJson("/api/reviews/" + reviewId + "/report",
                Map.of("reason", "重复举报"), reporter.session()));

        JsonNode reports = getJson("/api/admin/reports?status=PENDING", admin).path("data");
        assertEquals(1, reports.path("total").asLong());
        long reportId = reports.path("items").get(0).path("id").asLong();

        JsonNode handled = postOk("/api/admin/reports/" + reportId + "/handle",
                Map.of("action", "HIDE_REVIEW", "reason", "核实为广告内容"), admin).path("data");
        assertEquals("HIDDEN", handled.path("status").asText());

        JsonNode publicReviews = getJson("/api/products/" + PRODUCT_ID + "/reviews", null).path("data");
        assertEquals(0, publicReviews.path("total").asLong());

        JsonNode reporterMessages = getJson("/api/messages?type=REPORT", reporter.session()).path("data");
        assertTrue(reporterMessages.path("total").asLong() >= 1);
        assertTrue(reporterMessages.path("items").get(0).path("content").asText().contains("评价已隐藏"));

        // 第二条评价走驳回分支
        String secondOrder = completeOrder(consumer, merchant, addressId(consumer), mainSkuId(), "report-reject");
        long secondItem = firstOrderItemId(consumer, secondOrder);
        long secondReview = submitReview(consumer, secondOrder, secondItem, 4, "还可以").path("id").asLong();
        postOk("/api/reviews/" + secondReview + "/report",
                Map.of("reason", "恶意差评"), reporter.session());
        JsonNode pendingReports = getJson("/api/admin/reports?status=PENDING", admin).path("data");
        long secondReport = pendingReports.path("items").get(0).path("id").asLong();
        JsonNode rejected = postOk("/api/admin/reports/" + secondReport + "/handle",
                Map.of("action", "REJECT", "reason", "未发现违规"), admin).path("data");
        assertEquals("REJECTED", rejected.path("status").asText());
        JsonNode stillVisible = getJson("/api/products/" + PRODUCT_ID + "/reviews", null).path("data");
        assertEquals(1, stillVisible.path("total").asLong());

        JsonNode logs = getJson("/api/admin/logs?action=HANDLE_REPORT", admin).path("data");
        assertTrue(logs.path("total").asLong() >= 2);
        JsonNode hideLogs = getJson("/api/admin/logs?action=HIDE_REVIEW", admin).path("data");
        assertTrue(hideLogs.path("total").asLong() >= 1);
    }

    @Test
    void reviewWindowAndRefundedOrderAreRejected() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant = login("merchant", "Merchant@123");
        long addressId = addressId(consumer);
        long skuId = mainSkuId();

        String expiredOrder = completeOrder(consumer, merchant, addressId, skuId, "expired");
        Order expired = orderRepository.findByOrderNo(expiredOrder).orElseThrow();
        expired.setCompletedAt(LocalDateTime.now().minusDays(31));
        orderRepository.saveAndFlush(expired);
        long expiredItem = firstOrderItemId(consumer, expiredOrder);
        MvcResultAssertions.assertBadRequest(postJson("/api/orders/" + expiredOrder + "/reviews",
                Map.of("orderItemId", expiredItem, "rating", 5, "content", "超期评价"), consumer));

        String receiptOrder = createPaidOrder(consumer, addressId, skuId, "pending-receipt");
        postOk("/api/merchant/orders/" + receiptOrder + "/ship",
                Map.of("logisticsCompany", "顺丰速运", "logisticsNo", "SF-RECEIPT"), merchant);
        long receiptItem = firstOrderItemId(consumer, receiptOrder);
        MvcResultAssertions.assertBadRequest(postJson("/api/orders/" + receiptOrder + "/reviews",
                Map.of("orderItemId", receiptItem, "rating", 5, "content", "未完成评价"), consumer));

        String refundedOrder = completeOrder(consumer, merchant, addressId, skuId, "refunded");
        long refundedItem = firstOrderItemId(consumer, refundedOrder);
        JsonNode afterSale = postOk("/api/orders/" + refundedOrder + "/after-sales",
                Map.of("type", "ONLY_REFUND", "reason", "不想要了"), consumer).path("data");
        String afterSaleNo = afterSale.path("afterSaleNo").asText();
        postOk("/api/merchant/after-sales/" + afterSaleNo + "/approve", Map.of(), merchant);
        postOk("/api/merchant/after-sales/" + afterSaleNo + "/complete-refund", Map.of(), merchant);
        assertEquals("REFUNDED", getJson("/api/orders/" + refundedOrder, consumer)
                .path("data").path("status").asText());
        MvcResultAssertions.assertBadRequest(postJson("/api/orders/" + refundedOrder + "/reviews",
                Map.of("orderItemId", refundedItem, "rating", 5, "content", "已退款评价"), consumer));
    }

    @Test
    void reviewEachItemOnceAndAverageRating() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant = login("merchant", "Merchant@123");
        long addressId = addressId(consumer);
        long skuOne = mainSkuId();
        long skuTwo = altSkuId();

        JsonNode order = postOk("/api/orders", Map.of(
                "addressId", addressId,
                "items", List.of(
                        Map.of("skuId", skuOne, "quantity", 1),
                        Map.of("skuId", skuTwo, "quantity", 1)),
                "clientRequestId", "m3-multi-" + System.nanoTime()
        ), consumer).path("data");
        String orderNo = order.path("orderNo").asText();
        postOk("/api/orders/" + orderNo + "/pay", Map.of("result", "SUCCESS"), consumer);
        postOk("/api/merchant/orders/" + orderNo + "/ship",
                Map.of("logisticsCompany", "顺丰速运", "logisticsNo", "SF-MULTI"), merchant);
        postOk("/api/orders/" + orderNo + "/confirm", Map.of(), consumer);

        JsonNode detail = getJson("/api/orders/" + orderNo, consumer).path("data");
        assertEquals(2, detail.path("items").size());
        long first = detail.path("items").get(0).path("id").asLong();
        long second = detail.path("items").get(1).path("id").asLong();
        submitReview(consumer, orderNo, first, 5, "第一件不错");
        submitReview(consumer, orderNo, second, 3, "第二件一般");

        JsonNode reviews = getJson("/api/products/" + PRODUCT_ID + "/reviews", null).path("data");
        assertEquals(2, reviews.path("total").asLong());
        assertEquals(4.0, reviews.path("averageRating").asDouble(), 0.001);
        JsonNode refreshed = getJson("/api/orders/" + orderNo, consumer).path("data");
        assertTrue(refreshed.path("items").get(0).path("reviewed").asBoolean());
        assertTrue(refreshed.path("items").get(1).path("reviewed").asBoolean());
    }

    @Test
    void exchangeCompletionRestartsReviewWindow() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant = login("merchant", "Merchant@123");
        long addressId = addressId(consumer);
        long skuId = mainSkuId();
        String orderNo = completeOrder(consumer, merchant, addressId, skuId, "exchange-review");
        JsonNode afterSale = postOk("/api/orders/" + orderNo + "/after-sales",
                Map.of("type", "EXCHANGE", "reason", "尺码不合适"), consumer).path("data");
        String afterSaleNo = afterSale.path("afterSaleNo").asText();
        postOk("/api/merchant/after-sales/" + afterSaleNo + "/approve", Map.of(), merchant);
        postOk("/api/after-sales/" + afterSaleNo + "/return-logistics",
                Map.of("logisticsCompany", "圆通", "logisticsNo", "YT-REVIEW"), consumer);
        postOk("/api/merchant/after-sales/" + afterSaleNo + "/receive", Map.of(), merchant);
        postOk("/api/merchant/after-sales/" + afterSaleNo + "/reship",
                Map.of("exchangeSkuId", skuId, "quantity", 1,
                        "logisticsCompany", "顺丰速运", "logisticsNo", "SF-EXCHANGE-REVIEW"), merchant);

        Order order = orderRepository.findByOrderNo(orderNo).orElseThrow();
        assertEquals("COMPLETED", order.getStatus().name());
        order.setCompletedAt(LocalDateTime.now().minusDays(40));
        orderRepository.saveAndFlush(order);
        AfterSale completed = afterSaleRepository.findByAfterSaleNo(afterSaleNo).orElseThrow();
        assertEquals("COMPLETED", completed.getStatus().name());

        long itemId = firstOrderItemId(consumer, orderNo);
        JsonNode review = submitReview(consumer, orderNo, itemId, 5, "换货后很满意");
        assertEquals(5, review.path("rating").asInt());
        JsonNode detail = getJson("/api/orders/" + orderNo, consumer).path("data");
        assertTrue(LocalDateTime.parse(detail.path("reviewDeadline").asText())
                .isAfter(LocalDateTime.now().plusDays(20)));
    }

    @Test
    void onlyConsumerCanReportAndMerchantCannotModifyReview() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant = login("merchant", "Merchant@123");
        long addressId = addressId(consumer);
        String orderNo = completeOrder(consumer, merchant, addressId, mainSkuId(), "perm");
        long itemId = firstOrderItemId(consumer, orderNo);
        long reviewId = submitReview(consumer, orderNo, itemId, 5, "很好").path("id").asLong();

        assertEquals(403, postJson("/api/reviews/" + reviewId + "/report",
                Map.of("reason", "商家举报"), merchant).getResponse().getStatus());
        assertEquals(403, postJson("/api/admin/reviews/" + reviewId + "/hide",
                Map.of("reason", "商家隐藏"), merchant).getResponse().getStatus());
        assertEquals(403, postJson("/api/admin/reviews/" + reviewId + "/hide",
                Map.of("reason", "消费者隐藏"), consumer).getResponse().getStatus());
    }

    @Test
    void activeAfterSaleBlocksReviewAndRejectedAfterSaleAllowsIt() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant = login("merchant", "Merchant@123");
        long addressId = addressId(consumer);
        String orderNo = completeOrder(consumer, merchant, addressId, mainSkuId(), "after-sale-review");
        long itemId = firstOrderItemId(consumer, orderNo);

        JsonNode afterSale = postOk("/api/orders/" + orderNo + "/after-sales",
                Map.of("type", "ONLY_REFUND", "reason", "测试售后中"), consumer).path("data");
        String afterSaleNo = afterSale.path("afterSaleNo").asText();
        assertEquals("AFTER_SALE", getJson("/api/orders/" + orderNo, consumer)
                .path("data").path("status").asText());
        MvcResultAssertions.assertBadRequest(postJson("/api/orders/" + orderNo + "/reviews",
                Map.of("orderItemId", itemId, "rating", 5, "content", "售后中评价"), consumer));

        postOk("/api/merchant/after-sales/" + afterSaleNo + "/reject",
                Map.of("reason", "不符合售后条件"), merchant);
        assertEquals("COMPLETED", getJson("/api/orders/" + orderNo, consumer)
                .path("data").path("status").asText());
        JsonNode review = submitReview(consumer, orderNo, itemId, 4, "售后被拒后评价");
        assertEquals(4, review.path("rating").asInt());
    }

    private static final class MvcResultAssertions {
        private static void assertBadRequest(org.springframework.test.web.servlet.MvcResult result) {
            assertEquals(400, result.getResponse().getStatus());
        }
    }
}
