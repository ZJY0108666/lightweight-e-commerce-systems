package com.ec.platform.m3;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class M3MerchantAdminIntegrationTest extends M3TestSupport {

    @Test
    void merchantProductInventoryAndAdminForceOffFlow() throws Exception {
        MockHttpSession merchant = login("merchant", "Merchant@123");
        MockHttpSession admin = login("admin", "Admin@123");
        long categoryId = getJson("/api/categories", null).path("data").get(0).path("id").asLong();

        JsonNode created = postOk("/api/merchant/products", Map.of(
                "title", "M3测试轻食盒",
                "subtitle", "测试商品",
                "description", "用于 M3 后台验证",
                "categoryId", categoryId,
                "mainImage", "/products/pasta.svg",
                "status", "ON_SALE",
                "skus", List.of(Map.of(
                        "name", "标准份",
                        "priceCents", 2500,
                        "stock", 10,
                        "active", true))
        ), merchant).path("data");
        long productId = created.path("id").asLong();
        long skuId = created.path("skus").get(0).path("id").asLong();

        JsonNode publicProduct = getJson("/api/products/" + productId, null).path("data");
        assertEquals("M3测试轻食盒", publicProduct.path("title").asText());

        JsonNode list = getJson("/api/merchant/products?keyword=M3测试", merchant).path("data");
        assertTrue(list.path("total").asLong() >= 1);

        JsonNode updated = putOk("/api/merchant/products/" + productId, Map.of(
                "title", "M3测试轻食盒（改）",
                "subtitle", "测试商品改",
                "description", "更新后的介绍",
                "categoryId", categoryId,
                "mainImage", "/products/pasta.svg",
                "status", "ON_SALE",
                "skus", List.of(Map.of(
                        "id", skuId,
                        "name", "标准份",
                        "priceCents", 2600,
                        "stock", 20,
                        "active", true))
        ), merchant).path("data");
        assertEquals("M3测试轻食盒（改）", updated.path("title").asText());
        JsonNode publicUpdated = getJson("/api/products/" + productId, null).path("data");
        assertEquals(2600, publicUpdated.path("priceCents").asLong());
        assertEquals(20, publicUpdated.path("totalStock").asInt());

        JsonNode inventory = getJson("/api/merchant/inventory?keyword=M3测试", merchant).path("data");
        assertTrue(inventory.path("total").asLong() >= 1);
        JsonNode adjusted = postOk("/api/merchant/inventory/" + skuId + "/stock",
                Map.of("stock", 30, "reason", "盘点补货"), merchant).path("data");
        assertEquals(30, adjusted.path("stock").asInt());
        JsonNode stockLogs = getJson("/api/merchant/inventory/logs", merchant).path("data");
        assertTrue(stockLogs.path("total").asLong() >= 1);
        assertEquals("MANUAL", stockLogs.path("items").get(0).path("source").asText());
        assertEquals("盘点补货", stockLogs.path("items").get(0).path("reason").asText());

        postOk("/api/merchant/products/" + productId + "/status",
                Map.of("status", "OFF_SALE"), merchant);
        assertEquals(404, getResult("/api/products/" + productId, null).getResponse().getStatus());
        postOk("/api/merchant/products/" + productId + "/status",
                Map.of("status", "ON_SALE"), merchant);
        assertEquals(200, getResult("/api/products/" + productId, null).getResponse().getStatus());

        JsonNode forced = postOk("/api/admin/products/" + productId + "/force-off",
                Map.of("reason", "演示平台强制下架"), admin).path("data");
        assertEquals("FORCED_OFF", forced.path("status").asText());
        assertEquals(404, getResult("/api/products/" + productId, null).getResponse().getStatus());
        assertEquals(400, postJson("/api/merchant/products/" + productId + "/status",
                Map.of("status", "ON_SALE"), merchant).getResponse().getStatus());

        JsonNode restored = postOk("/api/admin/products/" + productId + "/restore",
                Map.of("reason", "整改完成，解除强制下架"), admin).path("data");
        assertEquals("ON_SALE", restored.path("status").asText());
        assertEquals(200, getResult("/api/products/" + productId, null).getResponse().getStatus());

        JsonNode shop = putOk("/api/merchant/shop", Map.of(
                "name", "轻食小铺（M3 改名）",
                "intro", "M3 测试店铺简介",
                "contact", "10:00–22:00",
                "returnAddress", "上海市徐汇区测试路 9 号"
        ), merchant).path("data");
        assertEquals("轻食小铺（M3 改名）", shop.path("name").asText());
        assertEquals("轻食小铺（M3 改名）",
                getJson("/api/shop", null).path("data").path("name").asText());
    }

    @Test
    void adminAccountCategoryMessagesAndOverviewFlow() throws Exception {
        MockHttpSession admin = login("admin", "Admin@123");
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant = login("merchant", "Merchant@123");
        Registered target = register("m3target01");

        JsonNode disabled = postOk("/api/admin/accounts/" + target.id() + "/status",
                Map.of("status", "DISABLED", "reason", "M3 测试禁用"), admin).path("data");
        assertEquals("DISABLED", disabled.path("status").asText());
        assertEquals(401, postJson("/api/auth/login",
                Map.of("username", "m3target01", "password", "Passw0rd!"), null)
                .getResponse().getStatus());
        assertEquals(401, getResult("/api/profile", target.session()).getResponse().getStatus());

        JsonNode restored = postOk("/api/admin/accounts/" + target.id() + "/status",
                Map.of("status", "ACTIVE", "reason", "M3 测试恢复"), admin).path("data");
        assertEquals("ACTIVE", restored.path("status").asText());
        login("m3target01", "Passw0rd!");

        long shopId = getJson("/api/shops", null).path("data").get(0).path("id").asLong();
        JsonNode merchant2 = postOk("/api/admin/accounts/merchants", Map.of(
                "username", "m3merchant01",
                "password", "Merchant@123",
                "nickname", "M3 商家",
                "phone", "13900002222",
                "shopId", shopId
        ), admin).path("data");
        assertEquals("MERCHANT", merchant2.path("role").asText());
        assertEquals(shopId, merchant2.path("shopId").asLong());
        assertTrue(merchant2.path("shopName").asText().length() > 0);
        MockHttpSession newMerchant = login("m3merchant01", "Merchant@123");
        assertEquals("MERCHANT", getJson("/api/auth/me", newMerchant)
                .path("data").path("role").asText());

        JsonNode category = postOk("/api/admin/categories",
                Map.of("name", "M3测试分类", "sortOrder", 9, "active", true), admin).path("data");
        long categoryId = category.path("id").asLong();
        JsonNode publicCategories = getJson("/api/categories", null).path("data");
        assertTrue(containsName(publicCategories, "M3测试分类"));
        putOk("/api/admin/categories/" + categoryId,
                Map.of("name", "M3测试分类（停用）", "sortOrder", 9, "active", false), admin);
        assertFalse(containsName(getJson("/api/categories", null).path("data"), "M3测试分类（停用）"));
        JsonNode adminCategories = getJson("/api/admin/categories", admin).path("data");
        assertTrue(containsName(adminCategories, "M3测试分类（停用）"));

        String orderNo = completeOrder(consumer, merchant, addressId(consumer), mainSkuId(), "messages");
        JsonNode merchantMessages = getJson("/api/messages?type=ORDER&size=50", merchant).path("data");
        assertTrue(hasTitle(merchantMessages, "新订单待发货"));
        assertTrue(hasTitle(merchantMessages, "订单已完成"));
        JsonNode consumerMessages = getJson("/api/messages?type=ORDER&size=50", consumer).path("data");
        assertTrue(hasTitle(consumerMessages, "支付成功"));
        assertTrue(hasTitle(consumerMessages, "商家已发货"));

        long unreadBefore = getJson("/api/messages/unread-count", consumer)
                .path("data").path("count").asLong();
        assertTrue(unreadBefore > 0);
        long firstMessageId = consumerMessages.path("items").get(0).path("id").asLong();
        postOk("/api/messages/" + firstMessageId + "/read", Map.of(), consumer);
        long unreadAfterOne = getJson("/api/messages/unread-count", consumer)
                .path("data").path("count").asLong();
        assertEquals(unreadBefore - 1, unreadAfterOne);
        postOk("/api/messages/read-all", Map.of(), consumer);
        assertEquals(0, getJson("/api/messages/unread-count", consumer)
                .path("data").path("count").asLong());

        JsonNode overview = getJson("/api/admin/overview", admin).path("data");
        assertTrue(overview.path("consumers").asLong() >= 2);
        assertTrue(overview.path("merchants").asLong() >= 2);
        assertTrue(overview.path("totalOrders").asLong() >= 1);
        assertTrue(overview.path("ordersByStatus").path("COMPLETED").asLong() >= 1);
        assertEquals(0, overview.path("productsForcedOff").asLong());

        JsonNode logs = getJson("/api/admin/logs", admin).path("data");
        assertTrue(logs.path("total").asLong() >= 4);
        JsonNode disableLogs = getJson("/api/admin/logs?action=DISABLE_USER", admin).path("data");
        assertTrue(disableLogs.path("total").asLong() >= 1);
        assertEquals("禁用账号", disableLogs.path("items").get(0).path("actionLabel").asText());
    }

    @Test
    void adminReadOnlyBoundariesAndRoleChecks() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant = login("merchant", "Merchant@123");
        MockHttpSession admin = login("admin", "Admin@123");
        String orderNo = createPaidOrder(consumer, addressId(consumer), mainSkuId(), "admin-readonly");

        assertEquals(403, getResult("/api/admin/overview", consumer).getResponse().getStatus());
        assertEquals(403, getResult("/api/admin/overview", merchant).getResponse().getStatus());
        assertEquals(403, getResult("/api/admin/accounts?role=CONSUMER", merchant)
                .getResponse().getStatus());

        JsonNode orders = getJson("/api/admin/orders?keyword=" + orderNo, admin).path("data");
        assertTrue(orders.path("total").asLong() >= 1);
        assertEquals("PENDING_SHIPMENT", orders.path("items").get(0).path("status").asText());
        assertEquals(200, getResult("/api/admin/orders/" + orderNo, admin)
                .getResponse().getStatus());
        assertEquals(200, getResult("/api/admin/after-sales", admin)
                .getResponse().getStatus());
        assertEquals(200, getResult("/api/admin/products", admin)
                .getResponse().getStatus());

        assertEquals(403, postJson("/api/orders/" + orderNo + "/cancel",
                Map.of(), admin).getResponse().getStatus());
        assertEquals(403, postJson("/api/merchant/orders/" + orderNo + "/ship",
                Map.of("logisticsCompany", "顺丰速运", "logisticsNo", "SF-ADMIN"), admin)
                .getResponse().getStatus());
        int adminCancelStatus = postJson("/api/admin/orders/" + orderNo + "/cancel",
                Map.of("reason", "管理员不应能取消"), admin).getResponse().getStatus();
        assertTrue(adminCancelStatus == 404 || adminCancelStatus == 405);
        int adminApproveStatus = postJson("/api/admin/after-sales/AS-NOT-EXIST/approve",
                Map.of(), admin).getResponse().getStatus();
        assertTrue(adminApproveStatus == 404 || adminApproveStatus == 405);
        int adminRestoreReviewStatus = postJson("/api/admin/reviews/1/restore",
                Map.of("reason", "不存在恢复接口"), admin).getResponse().getStatus();
        assertTrue(adminRestoreReviewStatus == 404 || adminRestoreReviewStatus == 405);

        assertEquals(403, getResult("/api/merchant/products", consumer).getResponse().getStatus());
        assertEquals(403, getResult("/api/merchant/reviews", consumer).getResponse().getStatus());
    }

    private boolean containsName(JsonNode array, String name) {
        for (JsonNode item : array) {
            if (name.equals(item.path("name").asText())) {
                return true;
            }
        }
        return false;
    }

    private boolean hasTitle(JsonNode page, String title) {
        for (JsonNode item : page.path("items")) {
            if (title.equals(item.path("title").asText())) {
                return true;
            }
        }
        return false;
    }
}
