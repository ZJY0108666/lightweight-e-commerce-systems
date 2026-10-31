package com.ec.platform.m4;

import com.ec.platform.catalog.Shop;
import com.ec.platform.catalog.ShopRepository;
import com.ec.platform.m3.M3TestSupport;
import com.ec.platform.user.Role;
import com.ec.platform.user.User;
import com.ec.platform.user.UserRepository;
import com.ec.platform.user.UserStatus;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class M4RbacIntegrationTest extends M3TestSupport {

    @Autowired
    private ShopRepository shopRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private org.springframework.core.env.Environment environment;

    @Test
    void adminLogsSupportDateFilterAndCsvExport() throws Exception {
        MockHttpSession admin = login("admin", "Admin@123");
        MockHttpSession consumer = login("consumer", "Consumer@123");

        JsonNode empty = getJson("/api/admin/logs?from=2099-01-01&to=2099-12-31", admin).path("data");
        assertEquals(0, empty.path("total").asLong());

        MvcResult export = getResult("/api/admin/logs/export?from=2099-01-01&to=2099-12-31", admin);
        assertEquals(200, export.getResponse().getStatus());
        assertTrue(export.getResponse().getContentType().startsWith("text/csv"));
        assertTrue(export.getResponse().getContentAsString(StandardCharsets.UTF_8)
                .contains("时间,操作人,动作,对象类型,对象,原因"));

        assertEquals(400, getResult("/api/admin/logs?from=not-a-date", admin).getResponse().getStatus());
        assertEquals(403, getResult("/api/admin/logs/export", consumer).getResponse().getStatus());
    }

    @Test
    void allRolesCanReachOwnPasswordChange() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant = login("merchant", "Merchant@123");
        MockHttpSession admin = login("admin", "Admin@123");
        Map<String, String> wrongOld = Map.of("oldPassword", "not-the-password", "newPassword", "NewPass@123");

        assertEquals(401, putJson("/api/profile/password", wrongOld, null).getResponse().getStatus());
        assertEquals(400, putJson("/api/profile/password", wrongOld, consumer).getResponse().getStatus());
        assertEquals(400, putJson("/api/profile/password", wrongOld, merchant).getResponse().getStatus());
        assertEquals(400, putJson("/api/profile/password", wrongOld, admin).getResponse().getStatus());
    }

    @Test
    void guestAndConsumerMatrix() throws Exception {
        assertEquals(200, getResult("/api/products", null).getResponse().getStatus());
        assertEquals(200, getResult("/api/products/1/reviews", null).getResponse().getStatus());
        assertEquals(401, getResult("/api/cart", null).getResponse().getStatus());
        assertEquals(401, getResult("/api/orders", null).getResponse().getStatus());
        assertEquals(401, getResult("/api/merchant/products", null).getResponse().getStatus());
        assertEquals(401, getResult("/api/admin/overview", null).getResponse().getStatus());

        MockHttpSession consumer = login("consumer", "Consumer@123");
        assertEquals(200, getResult("/api/cart", consumer).getResponse().getStatus());
        assertEquals(200, getResult("/api/addresses", consumer).getResponse().getStatus());
        assertEquals(200, getResult("/api/orders", consumer).getResponse().getStatus());
        assertEquals(200, getResult("/api/after-sales", consumer).getResponse().getStatus());
        assertEquals(200, getResult("/api/messages", consumer).getResponse().getStatus());

        assertEquals(403, getResult("/api/merchant/products", consumer).getResponse().getStatus());
        assertEquals(403, getResult("/api/admin/overview", consumer).getResponse().getStatus());
        assertEquals(403, postJson("/api/merchant/orders/ANY/ship",
                Map.of("logisticsCompany", "顺丰", "logisticsNo", "X"), consumer)
                .getResponse().getStatus());
        assertEquals(403, postJson("/api/admin/categories",
                Map.of("name", "越权分类", "sortOrder", 1, "active", true), consumer)
                .getResponse().getStatus());
    }

    @Test
    void consumerCannotReadOrOperateOtherConsumerData() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        Registered other = register("m4otherc" + System.nanoTime() % 100000);
        String orderNo = createPaidOrder(consumer, addressId(consumer), mainSkuId(), "other-scope");

        assertEquals(404, getResult("/api/orders/" + orderNo, other.session())
                .getResponse().getStatus());
        assertEquals(404, getResult("/api/orders/" + orderNo + "/reviews", other.session())
                .getResponse().getStatus());
        assertEquals(404, getResult("/api/after-sales/by-order/" + orderNo, other.session())
                .getResponse().getStatus());
        assertEquals(404, postJson("/api/orders/" + orderNo + "/cancel", Map.of(), other.session())
                .getResponse().getStatus());
        assertEquals(0, getJson("/api/orders", other.session()).path("data").path("total").asLong());
        assertEquals(0, getJson("/api/addresses", other.session()).path("data").size());
    }

    @Test
    void merchantMatrixAndShopDataScope() throws Exception {
        MockHttpSession merchant = login("merchant", "Merchant@123");
        assertEquals(200, getResult("/api/merchant/products", merchant).getResponse().getStatus());
        assertEquals(200, getResult("/api/merchant/orders", merchant).getResponse().getStatus());
        assertEquals(200, getResult("/api/merchant/after-sales", merchant).getResponse().getStatus());
        assertEquals(200, getResult("/api/merchant/reviews", merchant).getResponse().getStatus());
        assertEquals(200, getResult("/api/merchant/overview", merchant).getResponse().getStatus());
        assertEquals(200, getResult("/api/merchant/shop", merchant).getResponse().getStatus());
        assertEquals(403, getResult("/api/cart", merchant).getResponse().getStatus());
        assertEquals(403, getResult("/api/orders", merchant).getResponse().getStatus());
        assertEquals(403, getResult("/api/admin/overview", merchant).getResponse().getStatus());
        assertEquals(403, postJson("/api/orders", Map.of(
                "addressId", 1,
                "items", List.of(Map.of("skuId", 1, "quantity", 1)),
                "clientRequestId", "m4-merchant-denied"), merchant)
                .getResponse().getStatus());

        String suffix = String.valueOf(System.nanoTime() % 100000);
        Shop shop2 = new Shop();
        shop2.setName("M4跨店隔离店铺" + suffix);
        shop2.setIntro("测试第二店铺");
        shop2 = shopRepository.save(shop2);
        User merchant2 = new User();
        merchant2.setUsername("m4mer" + suffix);
        merchant2.setPasswordHash(passwordEncoder.encode("Merchant2@123"));
        merchant2.setNickname("M4第二商家");
        merchant2.setRole(Role.MERCHANT);
        merchant2.setStatus(UserStatus.ACTIVE);
        merchant2.setShopId(shop2.getId());
        userRepository.save(merchant2);
        MockHttpSession secondMerchant = login(merchant2.getUsername(), "Merchant2@123");

        long categoryId = getJson("/api/categories", null).path("data").get(0)
                .path("id").asLong();
        JsonNode product = postOk("/api/merchant/products", Map.of(
                "title", "M4跨店商品" + suffix,
                "subtitle", "第二店铺商品",
                "description", "用于数据范围测试",
                "categoryId", categoryId,
                "mainImage", "/products/pasta.svg",
                "status", "ON_SALE",
                "skus", List.of(Map.of(
                        "name", "标准份",
                        "priceCents", 2000,
                        "stock", 10,
                        "active", true))
        ), secondMerchant).path("data");
        long productId = product.path("id").asLong();

        assertEquals(404, getResult("/api/merchant/products/" + productId, merchant)
                .getResponse().getStatus());
        assertEquals(404, postJson("/api/merchant/products/" + productId + "/status",
                Map.of("status", "OFF_SALE"), merchant).getResponse().getStatus());

        MockHttpSession consumer = login("consumer", "Consumer@123");
        JsonNode order = postOk("/api/orders", Map.of(
                "addressId", addressId(consumer),
                "items", List.of(Map.of("skuId", product.path("skus").get(0).path("id").asLong(),
                        "quantity", 1)),
                "clientRequestId", "m4-shop-scope-" + System.nanoTime()
        ), consumer).path("data");
        String orderNo = order.path("orderNo").asText();
        postOk("/api/orders/" + orderNo + "/pay", Map.of("result", "SUCCESS"), consumer);

        assertEquals(404, getResult("/api/merchant/orders/" + orderNo, merchant)
                .getResponse().getStatus());
        assertEquals(404, postJson("/api/merchant/orders/" + orderNo + "/ship",
                Map.of("logisticsCompany", "顺丰", "logisticsNo", "SF-SCOPE"), merchant)
                .getResponse().getStatus());
        assertEquals(200, getResult("/api/merchant/orders/" + orderNo, secondMerchant)
                .getResponse().getStatus());
        assertEquals(200, postJson("/api/merchant/orders/" + orderNo + "/ship",
                Map.of("logisticsCompany", "顺丰", "logisticsNo", "SF-SCOPE"), secondMerchant)
                .getResponse().getStatus());
    }

    @Test
    void adminMatrixAndForbiddenTradeMutations() throws Exception {
        MockHttpSession admin = login("admin", "Admin@123");
        String[] readable = {
                "/api/admin/accounts?role=CONSUMER",
                "/api/admin/categories",
                "/api/admin/products",
                "/api/admin/orders",
                "/api/admin/after-sales",
                "/api/admin/reviews",
                "/api/admin/reports",
                "/api/admin/overview",
                "/api/admin/logs"
        };
        for (String path : readable) {
            assertEquals(200, getResult(path, admin).getResponse().getStatus(), path);
        }

        assertEquals(403, getResult("/api/cart", admin).getResponse().getStatus());
        assertEquals(403, getResult("/api/orders", admin).getResponse().getStatus());
        assertEquals(403, getResult("/api/merchant/products", admin).getResponse().getStatus());
        assertEquals(403, postJson("/api/orders", Map.of(
                "addressId", 1,
                "items", List.of(Map.of("skuId", 1, "quantity", 1)),
                "clientRequestId", "m4-admin-denied"), admin)
                .getResponse().getStatus());
        assertEquals(403, postJson("/api/merchant/orders/ANY/ship",
                Map.of("logisticsCompany", "顺丰", "logisticsNo", "X"), admin)
                .getResponse().getStatus());

        assertNotFoundOrMethodNotAllowed(postJson("/api/admin/orders/ANY/cancel",
                Map.of("reason", "管理员不能取消"), admin).getResponse().getStatus());
        assertNotFoundOrMethodNotAllowed(postJson("/api/admin/after-sales/ANY/approve",
                Map.of(), admin).getResponse().getStatus());
        assertNotFoundOrMethodNotAllowed(postJson("/api/admin/reviews/1/restore",
                Map.of("reason", "隐藏不可恢复"), admin).getResponse().getStatus());
        int deleteLogStatus = mockMvc.perform(delete("/api/admin/logs").session(admin)).andReturn()
                .getResponse().getStatus();
        assertNotFoundOrMethodNotAllowed(deleteLogStatus);

        assertEquals(400, getResult("/api/admin/accounts?role=ADMIN", admin)
                .getResponse().getStatus());
        assertEquals(404, postJson("/api/admin/accounts/3/status",
                Map.of("status", "DISABLED", "reason", "管理员不在范围"), admin)
                .getResponse().getStatus());
    }

    @Test
    void passwordIsBcryptAndSessionTimeoutIsConfigured() {
        User user = userRepository.findByUsername("consumer").orElseThrow();
        assertTrue(user.getPasswordHash().startsWith("$2"), "密码必须是 BCrypt 哈希");
        assertTrue(!user.getPasswordHash().contains("Consumer@123"), "不能存明文密码");
        assertEquals("30m", environment.getProperty("server.servlet.session.timeout"));
    }

    private void assertNotFoundOrMethodNotAllowed(int status) {
        assertTrue(status == 404 || status == 405, "expected 404/405 but was " + status);
    }
}
