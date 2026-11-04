package com.ec.platform.m9;

import com.ec.platform.m3.M3TestSupport;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class M9MultiShopIntegrationTest extends M3TestSupport {

    @Test
    void publicCatalogMenuAndReviewsAreShopScoped() throws Exception {
        JsonNode shops = getJson("/api/shops", null).path("data");
        assertEquals(2, shops.size());
        long shop1 = shops.get(0).path("id").asLong();
        long shop2 = shops.get(1).path("id").asLong();

        JsonNode products1 = getJson("/api/shops/" + shop1 + "/products?size=50", null)
                .path("data").path("items");
        JsonNode products2 = getJson("/api/shops/" + shop2 + "/products?size=50", null)
                .path("data").path("items");
        assertFalse(products1.isEmpty());
        assertFalse(products2.isEmpty());
        for (JsonNode product : products1) {
            assertEquals(shop1, product.path("shopId").asLong());
        }
        for (JsonNode product : products2) {
            assertEquals(shop2, product.path("shopId").asLong());
        }

        long first1 = products1.get(0).path("id").asLong();
        long first2 = products2.get(0).path("id").asLong();
        assertEquals(200, getResult("/api/shops/" + shop1 + "/products/" + first1, null)
                .getResponse().getStatus());
        assertEquals(404, getResult("/api/shops/" + shop1 + "/products/" + first2, null)
                .getResponse().getStatus());

        JsonNode legacy = getJson("/api/products?size=50", null)
                .path("data").path("items");
        assertFalse(legacy.isEmpty());
        for (JsonNode product : legacy) {
            assertEquals(shop1, product.path("shopId").asLong());
        }
        assertEquals(404, getResult("/api/products/" + first2, null).getResponse().getStatus());

        JsonNode menu1 = getJson("/api/shops/" + shop1 + "/daily-menu", null).path("data");
        JsonNode menu2 = getJson("/api/shops/" + shop2 + "/daily-menu", null).path("data");
        assertTrue(menu1.path("published").asBoolean());
        assertTrue(menu2.path("published").asBoolean());
        assertFalse(menu1.path("items").isEmpty());
        assertFalse(menu2.path("items").isEmpty());
        Set<Long> menu1Spus = new HashSet<>();
        for (JsonNode item : menu1.path("items")) {
            menu1Spus.add(item.path("spuId").asLong());
        }
        for (JsonNode item : menu2.path("items")) {
            assertFalse(menu1Spus.contains(item.path("spuId").asLong()),
                    "两家店的菜单不应共享 SPU");
        }

        assertEquals(404, getResult("/api/shops/" + shop1 + "/products/" + first2 + "/reviews", null)
                .getResponse().getStatus());

        MockHttpSession consumer = login("consumer", "Consumer@123");
        postOk("/api/favorites/" + first2, Map.of(), consumer);
        JsonNode favorites = getJson("/api/favorites", consumer).path("data");
        assertTrue(favorites.size() > 0);
        boolean found = false;
        for (JsonNode item : favorites) {
            if (item.path("id").asLong() == first2) {
                found = true;
                assertEquals(shop2, item.path("shopId").asLong());
                assertFalse(item.path("shopName").asText().isBlank());
            }
        }
        assertTrue(found);
    }

    @Test
    void merchantCannotAccessOtherShopResources() throws Exception {
        MockHttpSession merchant1 = login("merchant", "Merchant@123");
        MockHttpSession merchant2 = login("merchant2", "Merchant@123");
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession admin = login("admin", "Admin@123");

        JsonNode shops = getJson("/api/shops", null).path("data");
        long shop1 = shops.get(0).path("id").asLong();
        long shop2 = shops.get(1).path("id").asLong();
        assertEquals(shop1, getJson("/api/merchant/shop", merchant1).path("data").path("id").asLong());
        assertEquals(shop2, getJson("/api/merchant/shop", merchant2).path("data").path("id").asLong());

        JsonNode product2 = getJson("/api/shops/" + shop2 + "/products?size=1", null)
                .path("data").path("items").get(0);
        long product2Id = product2.path("id").asLong();
        assertEquals(404, getResult("/api/merchant/products/" + product2Id, merchant1)
                .getResponse().getStatus());
        assertEquals(200, getResult("/api/merchant/products/" + product2Id, merchant2)
                .getResponse().getStatus());

        JsonNode detail2 = getJson("/api/shops/" + shop2 + "/products/" + product2Id, null)
                .path("data");
        long skuId = detail2.path("skus").get(0).path("id").asLong();
        JsonNode order = postOk("/api/orders", Map.of(
                "addressId", addressId(consumer),
                "items", List.of(Map.of("skuId", skuId, "quantity", 1)),
                "clientRequestId", "m9-shop2-" + System.nanoTime()
        ), consumer).path("data");
        String orderNo = order.path("orderNo").asText();
        postOk("/api/orders/" + orderNo + "/pay", Map.of("result", "SUCCESS"), consumer);

        assertEquals(404, getResult("/api/merchant/orders/" + orderNo, merchant1)
                .getResponse().getStatus());
        assertEquals(200, getResult("/api/merchant/orders/" + orderNo, merchant2)
                .getResponse().getStatus());
        assertEquals(shop2, getJson("/api/merchant/orders/" + orderNo, merchant2)
                .path("data").path("shopId").asLong());
        assertFalse(getJson("/api/merchant/orders/" + orderNo, merchant2)
                .path("data").path("shopName").asText().isBlank());
        assertEquals(404, postJson("/api/merchant/orders/" + orderNo + "/ship",
                Map.of("logisticsCompany", "顺丰", "logisticsNo", "M9-SCOPE"), merchant1)
                .getResponse().getStatus());

        Map<String, Object> menuRequest = Map.of(
                "date", LocalDate.now().toString(),
                "cutoffAt", LocalDateTime.now().plusHours(2).withNano(0).toString(),
                "pickupNote", "M9 跨店菜单测试",
                "published", true,
                "items", List.of(Map.of("spuId", product2Id, "quota", 1, "sortOrder", 1))
        );
        assertEquals(404, putJson("/api/merchant/daily-menu", menuRequest, merchant1)
                .getResponse().getStatus());
        assertEquals(200, getResult("/api/admin/shops", admin).getResponse().getStatus());
    }

    @Test
    void adminCanCreateBindDisableAndEnableShop() throws Exception {
        MockHttpSession admin = login("admin", "Admin@123");
        String suffix = String.valueOf(System.nanoTime() % 100000);
        JsonNode created = postOk("/api/admin/shops", Map.of(
                "name", "M9测试店" + suffix,
                "intro", "M9 测试店铺",
                "contact", "9:00-18:00",
                "returnAddress", "上海市测试路 9 号"
        ), admin).path("data");
        long shopId = created.path("id").asLong();
        assertEquals("ACTIVE", created.path("status").asText());

        String username = "m9mer" + suffix;
        JsonNode merchant = postOk("/api/admin/accounts/merchants", Map.of(
                "username", username,
                "password", "Merchant@123",
                "nickname", "M9测试商家",
                "phone", "13900003333",
                "shopId", shopId
        ), admin).path("data");
        assertEquals(shopId, merchant.path("shopId").asLong());
        assertEquals(created.path("name").asText(), merchant.path("shopName").asText());

        MockHttpSession merchantSession = login(username, "Merchant@123");
        assertEquals(shopId, getJson("/api/merchant/shop", merchantSession)
                .path("data").path("id").asLong());
        assertEquals(200, getResult("/api/merchant/products", merchantSession)
                .getResponse().getStatus());
        assertEquals(200, getResult("/api/shops/" + shopId, null).getResponse().getStatus());

        assertEquals(200, postJson("/api/admin/shops/" + shopId + "/status",
                Map.of("status", "DISABLED", "reason", "M9 停用测试"), admin)
                .getResponse().getStatus());
        assertEquals(404, getResult("/api/shops/" + shopId, null).getResponse().getStatus());
        assertEquals(403, getResult("/api/merchant/products", merchantSession)
                .getResponse().getStatus());

        assertEquals(200, postJson("/api/admin/shops/" + shopId + "/status",
                Map.of("status", "ACTIVE", "reason", "M9 启用测试"), admin)
                .getResponse().getStatus());
        assertEquals(200, getResult("/api/shops/" + shopId, null).getResponse().getStatus());
        assertEquals(200, getResult("/api/merchant/products", merchantSession)
                .getResponse().getStatus());

        assertEquals(400, postJson("/api/admin/accounts/merchants", Map.of(
                "username", "m9bad" + suffix,
                "password", "Merchant@123",
                "nickname", "M9无店商家"
        ), admin).getResponse().getStatus());
    }

    @Test
    void disabledShopItemCannotBeCheckedOut() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession admin = login("admin", "Admin@123");
        JsonNode shops = getJson("/api/shops", null).path("data");
        long shop2 = shops.get(1).path("id").asLong();
        JsonNode product = getJson("/api/shops/" + shop2 + "/products?size=1", null)
                .path("data").path("items").get(0);
        long productId = product.path("id").asLong();
        JsonNode detail = getJson("/api/shops/" + shop2 + "/products/" + productId, null)
                .path("data");
        long skuId = detail.path("skus").get(0).path("id").asLong();
        postOk("/api/cart", Map.of("skuId", skuId, "quantity", 1), consumer);

        assertEquals(200, postJson("/api/admin/shops/" + shop2 + "/status",
                Map.of("status", "DISABLED", "reason", "M9 购物车测试"), admin)
                .getResponse().getStatus());
        JsonNode cart = getJson("/api/cart", consumer).path("data");
        boolean found = false;
        for (JsonNode item : cart) {
            if (item.path("shopId").asLong() == shop2) {
                found = true;
                assertFalse(item.path("shopActive").asBoolean());
                assertFalse(item.path("valid").asBoolean());
                assertEquals("店铺已停用", item.path("invalidReason").asText());
            }
        }
        assertTrue(found);
        assertEquals(400, postJson("/api/orders", Map.of(
                "addressId", addressId(consumer),
                "items", List.of(Map.of("skuId", skuId, "quantity", 1)),
                "clientRequestId", "m9-disabled-" + System.nanoTime()
        ), consumer).getResponse().getStatus());
        assertEquals(404, getResult("/api/shops/" + shop2, null).getResponse().getStatus());

        assertEquals(200, postJson("/api/admin/shops/" + shop2 + "/status",
                Map.of("status", "ACTIVE", "reason", "M9 恢复测试"), admin)
                .getResponse().getStatus());
    }

    @Test
    void menuAndSubscriptionReserveArePerShop() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        JsonNode shops = getJson("/api/shops", null).path("data");
        long shop1 = shops.get(0).path("id").asLong();
        long shop2 = shops.get(1).path("id").asLong();
        JsonNode menu1 = getJson("/api/shops/" + shop1 + "/daily-menu", null).path("data");
        JsonNode menu2 = getJson("/api/shops/" + shop2 + "/daily-menu", null).path("data");
        assertTrue(menu1.path("published").asBoolean());
        assertTrue(menu2.path("published").asBoolean());

        JsonNode item1 = menu1.path("items").get(0);
        JsonNode item2 = menu2.path("items").get(0);
        long spu1 = item1.path("spuId").asLong();
        int remaining1Before = item1.path("remaining").asInt();
        int remaining2Before = item2.path("remaining").asInt();

        String weekday = LocalDate.now().getDayOfWeek().name().substring(0, 3);
        JsonNode subscription = postOk("/api/subscriptions", Map.of(
                "spuId", spu1,
                "pickupSlot", "11:30-12:00",
                "weekdays", List.of(weekday),
                "startDate", LocalDate.now().toString(),
                "quantity", 2
        ), consumer).path("data");
        long subscriptionId = subscription.path("id").asLong();
        assertEquals(shop1, subscription.path("shopId").asLong());
        assertFalse(subscription.path("shopName").asText().isBlank());

        JsonNode menu1After = getJson("/api/shops/" + shop1 + "/daily-menu", null).path("data");
        JsonNode menu2After = getJson("/api/shops/" + shop2 + "/daily-menu", null).path("data");
        assertEquals(remaining1Before - 2, itemBySpu(menu1After, spu1).path("remaining").asInt());
        assertEquals(remaining2Before, itemBySpu(menu2After, item2.path("spuId").asLong())
                .path("remaining").asInt());

        postOk("/api/subscriptions/" + subscriptionId + "/pause", Map.of(), consumer);
        JsonNode paused = getJson("/api/shops/" + shop1 + "/daily-menu", null).path("data");
        assertEquals(remaining1Before, itemBySpu(paused, spu1).path("remaining").asInt());

        postOk("/api/subscriptions/" + subscriptionId + "/resume", Map.of(), consumer);
        JsonNode resumed = getJson("/api/shops/" + shop1 + "/daily-menu", null).path("data");
        assertEquals(remaining1Before - 2, itemBySpu(resumed, spu1).path("remaining").asInt());

        postOk("/api/subscriptions/" + subscriptionId + "/cancel", Map.of(), consumer);
        JsonNode cancelled = getJson("/api/shops/" + shop1 + "/daily-menu", null).path("data");
        assertEquals(remaining1Before, itemBySpu(cancelled, spu1).path("remaining").asInt());
    }

    @Test
    void disablingShopWithOpenOrderReturnsConflict() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession admin = login("admin", "Admin@123");
        JsonNode shops = getJson("/api/shops", null).path("data");
        long shop2 = shops.get(1).path("id").asLong();
        JsonNode product = getJson("/api/shops/" + shop2 + "/products?size=1", null)
                .path("data").path("items").get(0);
        JsonNode detail = getJson("/api/shops/" + shop2 + "/products/" + product.path("id").asLong(), null)
                .path("data");
        long skuId = detail.path("skus").get(0).path("id").asLong();
        JsonNode order = postOk("/api/orders", Map.of(
                "addressId", addressId(consumer),
                "items", List.of(Map.of("skuId", skuId, "quantity", 1)),
                "clientRequestId", "m9-conflict-" + System.nanoTime()
        ), consumer).path("data");
        postOk("/api/orders/" + order.path("orderNo").asText() + "/pay",
                Map.of("result", "SUCCESS"), consumer);

        assertEquals(409, postJson("/api/admin/shops/" + shop2 + "/status",
                Map.of("status", "DISABLED", "reason", "M9 冲突测试"), admin)
                .getResponse().getStatus());
    }

    private JsonNode itemBySpu(JsonNode menu, long spuId) {
        for (JsonNode item : menu.path("items")) {
            if (item.path("spuId").asLong() == spuId) {
                return item;
            }
        }
        fail("menu item not found: " + spuId);
        return null;
    }
}
