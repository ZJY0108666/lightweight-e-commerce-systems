package com.ec.platform.m6;

import com.ec.platform.m3.M3TestSupport;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class M6ProductMvpIntegrationTest extends M3TestSupport {

    @Test
    void productListSupportsGoalAndDietFilters() throws Exception {
        JsonNode fatLoss = getJson("/api/products?goal=FAT_LOSS&page=1&size=50", null).path("data");
        assertTrue(fatLoss.path("total").asLong() > 0);
        fatLoss.path("items").forEach(item ->
                assertTrue(item.path("goalTags").asText().contains("FAT_LOSS")));

        JsonNode vegetarian = getJson("/api/products?dietTag=VEGETARIAN&page=1&size=50", null).path("data");
        assertTrue(vegetarian.path("total").asLong() > 0);
        vegetarian.path("items").forEach(item ->
                assertTrue(item.path("dietTags").asText().contains("VEGETARIAN")));
    }

    @Test
    void dailyMenuQuotaIsReservedOnPaymentAndBlocksOversell() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant = login("merchant", "Merchant@123");
        long addressId = addressId(consumer);
        String today = LocalDate.now().toString();
        String cutoff = LocalDateTime.now().plusHours(1).withNano(0).toString();

        MvcResultAssertions.assertBadRequest(putJson("/api/merchant/daily-menu", Map.of(
                "date", today,
                "cutoffAt", cutoff,
                "pickupNote", "超库存测试",
                "published", true,
                "items", List.of(Map.of("spuId", 1, "quota", 999, "sortOrder", 0))
        ), merchant));

        putOk("/api/merchant/daily-menu", Map.of(
                "date", today,
                "cutoffAt", cutoff,
                "pickupNote", "测试自提 12:00",
                "published", true,
                "items", List.of(Map.of("spuId", 1, "quota", 2, "sortOrder", 0))
        ), merchant);

        JsonNode menu = getJson("/api/daily-menu", null).path("data");
        assertTrue(menu.path("published").asBoolean());
        assertEquals(2, menu.path("items").get(0).path("remaining").asInt());

        JsonNode order = postOk("/api/orders", Map.of(
                "addressId", addressId,
                "items", List.of(Map.of("skuId", mainSkuId(), "quantity", 2)),
                "clientRequestId", "m6-menu-" + System.nanoTime()
        ), consumer).path("data");
        postOk("/api/orders/" + order.path("orderNo").asText() + "/pay",
                Map.of("result", "SUCCESS"), consumer);

        JsonNode afterPay = getJson("/api/daily-menu", null).path("data");
        assertEquals(0, afterPay.path("items").get(0).path("remaining").asInt());
        assertTrue(afterPay.path("items").get(0).path("soldOut").asBoolean());

        MvcResultAssertions.assertBadRequest(postJson("/api/orders", Map.of(
                "addressId", addressId,
                "items", List.of(Map.of("skuId", mainSkuId(), "quantity", 1)),
                "clientRequestId", "m6-menu-oversell-" + System.nanoTime()
        ), consumer));
    }

    @Test
    void subscriptionReservesDailyMenuPortions() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant = login("merchant", "Merchant@123");
        long addressId = addressId(consumer);
        String today = LocalDate.now().toString();
        String cutoff = LocalDateTime.now().plusHours(1).withNano(0).toString();

        postOk("/api/subscriptions", Map.of(
                "spuId", 1,
                "pickupSlot", "12:00-12:30",
                "weekdays", List.of("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN"),
                "startDate", today,
                "quantity", 1
        ), consumer);

        putOk("/api/merchant/daily-menu", Map.of(
                "date", today,
                "cutoffAt", cutoff,
                "pickupNote", "订阅预留测试",
                "published", true,
                "items", List.of(Map.of("spuId", 1, "quota", 2, "sortOrder", 0))
        ), merchant);

        JsonNode menu = getJson("/api/daily-menu", null).path("data");
        assertEquals(1, menu.path("items").get(0).path("subscriptionPortions").asInt());
        assertEquals(1, menu.path("items").get(0).path("remaining").asInt());

        JsonNode order = postOk("/api/orders", Map.of(
                "addressId", addressId,
                "items", List.of(Map.of("skuId", mainSkuId(), "quantity", 1)),
                "clientRequestId", "m8-sub-reserve-" + System.nanoTime()
        ), consumer).path("data");
        postOk("/api/orders/" + order.path("orderNo").asText() + "/pay",
                Map.of("result", "SUCCESS"), consumer);
        assertEquals(0, getJson("/api/daily-menu", null).path("data")
                .path("items").get(0).path("remaining").asInt());

        MvcResultAssertions.assertBadRequest(postJson("/api/orders", Map.of(
                "addressId", addressId,
                "items", List.of(Map.of("skuId", mainSkuId(), "quantity", 1)),
                "clientRequestId", "m8-sub-over-" + System.nanoTime()
        ), consumer));
    }

    @Test
    void mealSubscriptionCanPauseResumeCancelAndMerchantSeesPrep() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant = login("merchant", "Merchant@123");
        String today = LocalDate.now().toString();

        JsonNode created = postOk("/api/subscriptions", Map.of(
                "spuId", 1,
                "pickupSlot", "12:00-12:30",
                "weekdays", List.of("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN"),
                "startDate", today,
                "quantity", 1
        ), consumer).path("data");
        long id = created.path("id").asLong();
        assertEquals("ACTIVE", created.path("status").asText());

        assertTrue(getJson("/api/subscriptions/mine", consumer).path("data").size() >= 1);
        JsonNode prep = getJson("/api/merchant/subscriptions?date=" + today, merchant).path("data");
        assertEquals(1, prep.path("totalPortions").asInt());

        postOk("/api/subscriptions/" + id + "/pause", Map.of(), consumer);
        assertEquals(0, getJson("/api/merchant/subscriptions?date=" + today, merchant)
                .path("data").path("totalPortions").asInt());

        postOk("/api/subscriptions/" + id + "/resume", Map.of(), consumer);
        assertEquals(1, getJson("/api/merchant/subscriptions?date=" + today, merchant)
                .path("data").path("totalPortions").asInt());

        JsonNode cancelled = postOk("/api/subscriptions/" + id + "/cancel", Map.of(), consumer).path("data");
        assertEquals("CANCELLED", cancelled.path("status").asText());
    }

    @Test
    void aiBriefReviewReplyAndCustomerSegmentsWork() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant = login("merchant", "Merchant@123");
        long addressId = addressId(consumer);
        String orderNo = completeOrder(consumer, merchant, addressId, mainSkuId(), "m6-ai");
        long itemId = firstOrderItemId(consumer, orderNo);
        JsonNode review = submitReview(consumer, orderNo, itemId, 2, "分量有点少，口味不错");

        JsonNode brief = getJson("/api/merchant/ai/daily-brief", merchant).path("data");
        assertFalse(brief.path("summary").asText().isBlank());
        assertTrue(brief.path("todayOrders").asLong() >= 1);
        assertTrue(brief.path("topItems").size() >= 1);
        assertTrue(brief.path("negativeReviews").asLong() >= 1);
        assertTrue(brief.path("prepSuggestions").size() >= 1);
        assertTrue(brief.path("prepSuggestions").get(0).has("confidence"));
        assertTrue(brief.path("prepSuggestions").get(0).has("salesDays"));

        JsonNode reply = postOk("/api/merchant/ai/review-reply",
                Map.of("reviewId", review.path("id").asLong()), merchant).path("data");
        assertFalse(reply.path("draft").asText().isBlank());

        JsonNode segments = getJson("/api/merchant/customers/segments", merchant).path("data");
        assertTrue(segments.path("customers").size() >= 1);
        JsonNode first = segments.path("customers").get(0);
        assertFalse(first.path("segment").asText().isBlank());

        long consumerId = getJson("/api/auth/me", consumer).path("data").path("id").asLong();
        JsonNode reminded = postOk("/api/merchant/customers/remind",
                Map.of("userIds", List.of(consumerId)), merchant).path("data");
        assertEquals(1, reminded.path("sent").asInt());
    }

    private static final class MvcResultAssertions {
        private static void assertBadRequest(org.springframework.test.web.servlet.MvcResult result) {
            assertEquals(400, result.getResponse().getStatus());
        }
    }
}
