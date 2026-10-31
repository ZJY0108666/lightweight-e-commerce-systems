package com.ec.platform.m5;

import com.ec.platform.m3.M3TestSupport;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import java.time.LocalDate;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MBatchIntegrationTest extends M3TestSupport {

    @Test
    void orderAndAfterSaleSearchSupportKeywordAndDateRange() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant = login("merchant", "Merchant@123");
        long addressId = addressId(consumer);
        long skuId = mainSkuId();
        String orderNo = createPaidOrder(consumer, addressId, skuId, "batch-search");

        JsonNode byKeyword = getJson("/api/orders?keyword=" + orderNo, consumer).path("data");
        assertEquals(1, byKeyword.path("total").asLong());
        assertEquals(orderNo, byKeyword.path("items").get(0).path("orderNo").asText());

        assertEquals(0, getJson("/api/orders?from=2099-01-01&to=2099-12-31", consumer)
                .path("data").path("total").asLong());
        assertEquals(400, getResult("/api/orders?from=2099-12-31&to=2099-01-01", consumer)
                .getResponse().getStatus());

        JsonNode merchantByKeyword = getJson("/api/merchant/orders?keyword=" + orderNo, merchant).path("data");
        assertEquals(1, merchantByKeyword.path("total").asLong());
        assertEquals(0, getJson("/api/merchant/orders?from=2099-01-01&to=2099-12-31", merchant)
                .path("data").path("total").asLong());

        JsonNode afterSale = postOk("/api/orders/" + orderNo + "/after-sales",
                Map.of("type", "ONLY_REFUND", "reason", "批量筛选验证"), consumer).path("data");
        String afterSaleNo = afterSale.path("afterSaleNo").asText();

        JsonNode consumerSales = getJson("/api/after-sales?keyword=" + afterSaleNo, consumer).path("data");
        assertEquals(1, consumerSales.path("total").asLong());
        assertEquals(afterSaleNo, consumerSales.path("items").get(0).path("afterSaleNo").asText());
        assertEquals(1, getJson("/api/merchant/after-sales?keyword=" + afterSaleNo, merchant)
                .path("data").path("total").asLong());
        assertEquals(0, getJson("/api/after-sales?from=2099-01-01&to=2099-12-31", consumer)
                .path("data").path("total").asLong());
    }

    @Test
    void adminTrendsAggregateDailyOrdersRevenueUsersAndAfterSales() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant = login("merchant", "Merchant@123");
        MockHttpSession admin = login("admin", "Admin@123");
        long addressId = addressId(consumer);
        String orderNo = createPaidOrder(consumer, addressId, mainSkuId(), "trend");
        postOk("/api/orders/" + orderNo + "/after-sales",
                Map.of("type", "ONLY_REFUND", "reason", "趋势统计验证"), consumer);

        String today = LocalDate.now().toString();
        JsonNode trend = getJson("/api/admin/trends?from=" + today + "&to=" + today, admin).path("data");
        assertEquals(today, trend.path("from").asText());
        assertEquals(1, trend.path("daily").size());
        assertTrue(trend.path("totalOrders").asLong() >= 1);
        assertTrue(trend.path("revenueCents").asLong() > 0);
        assertTrue(trend.path("totalAfterSales").asLong() >= 1);
        assertTrue(trend.path("topProducts").size() >= 1);

        JsonNode defaultTrend = getJson("/api/admin/trends", admin).path("data");
        assertEquals(7, defaultTrend.path("daily").size());
        assertEquals(400, getResult("/api/admin/trends?from=2099-12-31&to=2099-01-01", admin)
                .getResponse().getStatus());
        assertEquals(403, getResult("/api/admin/trends", consumer).getResponse().getStatus());
    }

    @Test
    void productListSupportsPriceRangeAndInStock() throws Exception {
        JsonNode all = getJson("/api/products?page=1&size=50", null).path("data");
        assertTrue(all.path("total").asLong() > 0);
        JsonNode first = all.path("items").get(0);
        long exactPrice = first.path("priceCents").asLong();

        JsonNode exact = getJson("/api/products?minPriceCents=" + exactPrice
                + "&maxPriceCents=" + exactPrice + "&page=1&size=50", null).path("data");
        assertTrue(exact.path("total").asLong() > 0);
        exact.path("items").forEach(item -> assertEquals(exactPrice, item.path("priceCents").asLong()));

        JsonNode inStock = getJson("/api/products?inStock=true&page=1&size=50", null).path("data");
        assertTrue(inStock.path("total").asLong() > 0);
        inStock.path("items").forEach(item -> assertFalse(item.path("soldOut").asBoolean()));

        assertEquals(400, getResult("/api/products?minPriceCents=100&maxPriceCents=1", null)
                .getResponse().getStatus());
        assertEquals(0, getJson("/api/products?minPriceCents=0&maxPriceCents=1", null)
                .path("data").path("total").asLong());
    }

    @Test
    void myReviewsListsOwnReviewsAndHidesDeletedOnes() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant = login("merchant", "Merchant@123");
        MockHttpSession admin = login("admin", "Admin@123");
        long addressId = addressId(consumer);
        String orderNo = completeOrder(consumer, merchant, addressId, mainSkuId(), "my-reviews");
        long itemId = firstOrderItemId(consumer, orderNo);
        JsonNode review = submitReview(consumer, orderNo, itemId, 5, "我的评价接口验证");

        JsonNode mine = getJson("/api/reviews/mine?page=1&size=50", consumer).path("data");
        assertTrue(mine.path("total").asLong() >= 1);
        assertTrue(mine.path("items").findValues("orderNo").stream()
                .anyMatch(node -> orderNo.equals(node.asText())));

        long reviewId = review.path("id").asLong();
        postOk("/api/admin/reviews/" + reviewId + "/hide", Map.of("reason", "评价接口测试隐藏"), admin);
        JsonNode afterHide = getJson("/api/reviews/mine?page=1&size=50", consumer).path("data");
        JsonNode hidden = null;
        for (JsonNode item : afterHide.path("items")) {
            if (item.path("id").asLong() == reviewId) {
                hidden = item;
                break;
            }
        }
        assertTrue(hidden != null);
        assertTrue(hidden.path("hidden").asBoolean());
        assertEquals("评价接口测试隐藏", hidden.path("hiddenReason").asText());

        assertEquals(403, getResult("/api/reviews/mine", merchant).getResponse().getStatus());
    }

    @Test
    void adminCanResetConsumerPasswordAndOldSessionIsInvalidated() throws Exception {
        String username = "mbpass" + System.nanoTime() % 100000;
        Registered target = register(username);
        MockHttpSession admin = login("admin", "Admin@123");

        postOk("/api/admin/accounts/" + target.id() + "/reset-password",
                Map.of("newPassword", "NewPass@123"), admin);
        assertEquals(401, getResult("/api/messages", target.session()).getResponse().getStatus());
        MockHttpSession targetNewSession = login(username, "NewPass@123");

        assertEquals(403, postJson("/api/admin/accounts/" + target.id() + "/reset-password",
                Map.of("newPassword", "OtherPass@123"), targetNewSession).getResponse().getStatus());
        assertEquals(400, postJson("/api/admin/accounts/" + target.id() + "/reset-password",
                Map.of("newPassword", "123"), admin).getResponse().getStatus());
    }

    @Test
    void selfPasswordChangeInvalidatesExistingSession() throws Exception {
        String username = "mbself" + System.nanoTime() % 100000;
        Registered target = register(username);

        putOk("/api/profile/password",
                Map.of("oldPassword", "Passw0rd!", "newPassword", "NewSelf@123"), target.session());
        assertEquals(401, getResult("/api/messages", target.session()).getResponse().getStatus());
        login(username, "NewSelf@123");
    }
}
