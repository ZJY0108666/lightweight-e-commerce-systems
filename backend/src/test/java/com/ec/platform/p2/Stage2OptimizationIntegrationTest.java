package com.ec.platform.p2;

import com.ec.platform.m3.M3TestSupport;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class Stage2OptimizationIntegrationTest extends M3TestSupport {

    @Test
    void batchOrderAfterSaleAndCartListingsPreserveFields() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant = login("merchant", "Merchant@123");
        MockHttpSession admin = login("admin", "Admin@123");
        long addrId = addressId(consumer);

        JsonNode shops = getJson("/api/shops", null).path("data");
        long shop1 = shops.get(0).path("id").asLong();
        long shop2 = shops.get(1).path("id").asLong();
        long sku1 = mainSkuId();
        long product2 = getJson("/api/shops/" + shop2 + "/products?size=1", null)
                .path("data").path("items").get(0).path("id").asLong();
        long sku2 = getJson("/api/shops/" + shop2 + "/products/" + product2, null)
                .path("data").path("skus").get(0).path("id").asLong();

        // Add both shops to cart and verify batch CartService.list()
        postOk("/api/cart", Map.of("skuId", sku1, "quantity", 1), consumer);
        postOk("/api/cart", Map.of("skuId", sku2, "quantity", 2), consumer);
        JsonNode cart = getJson("/api/cart", consumer).path("data");
        assertTrue(cart.size() >= 2);
        for (JsonNode item : cart) {
            assertTrue(item.path("shopActive").asBoolean());
            assertFalse(item.path("shopName").asText().isBlank());
        }

        // Create orders in both shops and apply after-sale on order1
        String order1 = createPaidOrder(consumer, addrId, sku1, "s2-o1");
        String order2 = createPaidOrder(consumer, addrId, sku2, "s2-o2");
        postOk("/api/orders/" + order1 + "/after-sales", Map.of(
                "type", "ONLY_REFUND",
                "reason", "Stage2 批量列表测试"
        ), consumer);

        // Consumer, Merchant, and Admin order lists all populate shopName and items
        JsonNode consumerOrders = getJson("/api/orders?size=20", consumer).path("data").path("items");
        assertTrue(consumerOrders.size() >= 2);
        for (JsonNode row : consumerOrders) {
            assertFalse(row.path("shopName").asText().isBlank());
            assertFalse(row.path("items").isEmpty());
        }
        JsonNode merchantOrders = getJson("/api/merchant/orders?size=20", merchant).path("data").path("items");
        assertTrue(merchantOrders.size() >= 1);
        assertEquals(shop1, merchantOrders.get(0).path("shopId").asLong());
        JsonNode adminOrders = getJson("/api/admin/orders?size=20", admin).path("data").path("items");
        assertTrue(adminOrders.size() >= 2);
        assertTrue(hasOrderNo(adminOrders, order2));

        // Consumer, Merchant, and Admin after-sale lists populate order info & shopName
        JsonNode consumerAs = getJson("/api/after-sales?size=20", consumer).path("data").path("items");
        assertTrue(consumerAs.size() >= 1);
        assertFalse(consumerAs.get(0).path("shopName").asText().isBlank());
        assertFalse(consumerAs.get(0).path("items").isEmpty());

        JsonNode merchantAs = getJson("/api/merchant/after-sales?size=20", merchant).path("data").path("items");
        assertTrue(merchantAs.size() >= 1);

        JsonNode adminAs = getJson("/api/admin/after-sales?size=20", admin).path("data").path("items");
        assertTrue(adminAs.size() >= 1);
        assertFalse(adminAs.get(0).path("receiver").asText().isBlank());
    }

    @Test
    void adminTrendSqlAggregationComputesDailyAndTopProducts() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession admin = login("admin", "Admin@123");
        long addrId = addressId(consumer);

        String orderNo = createPaidOrder(consumer, addrId, mainSkuId(), "s2-trend");
        postOk("/api/orders/" + orderNo + "/after-sales", Map.of(
                "type", "ONLY_REFUND",
                "reason", "Stage2 趋势统计"
        ), consumer);
        register("s2trend" + System.nanoTime() % 100000);

        String today = LocalDate.now().toString();
        JsonNode trend = getJson("/api/admin/trends?from=" + today + "&to=" + today, admin).path("data");
        assertTrue(trend.path("totalOrders").asLong() >= 1);
        assertTrue(trend.path("revenueCents").asLong() >= 3200);
        assertTrue(trend.path("newUsers").asLong() >= 1);
        assertTrue(trend.path("totalAfterSales").asLong() >= 1);
        assertEquals(1, trend.path("daily").size());

        JsonNode topProducts = trend.path("topProducts");
        assertFalse(topProducts.isEmpty());
        assertTrue(topProducts.size() <= 5);
        long prevRevenue = Long.MAX_VALUE;
        for (JsonNode product : topProducts) {
            long rev = product.path("revenueCents").asLong();
            assertTrue(rev <= prevRevenue);
            prevRevenue = rev;
            assertFalse(product.path("shopName").asText().isBlank());
        }
    }

    @Test
    void mealSubscriptionCalculatesUnitAndWeeklyPriceAndPaidAt() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        String today = LocalDate.now().toString();

        JsonNode created = postOk("/api/subscriptions", Map.of(
                "spuId", 1,
                "pickupSlot", "12:00-12:30",
                "weekdays", List.of("MON", "WED", "FRI"),
                "startDate", today,
                "quantity", 2
        ), consumer).path("data");

        assertEquals(3200L, created.path("unitPriceCents").asLong());
        assertEquals(3200L * 2 * 3, created.path("weeklyPriceCents").asLong());
        assertFalse(created.path("paidAt").isNull());

        JsonNode mine = getJson("/api/subscriptions/mine", consumer).path("data");
        assertEquals(1, mine.size());
        assertEquals(19200L, mine.get(0).path("weeklyPriceCents").asLong());
    }

    private boolean hasOrderNo(JsonNode items, String orderNo) {
        for (JsonNode item : items) {
            if (orderNo.equals(item.path("orderNo").asText())) {
                return true;
            }
        }
        return false;
    }
}
