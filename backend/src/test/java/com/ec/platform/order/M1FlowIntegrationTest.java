package com.ec.platform.order;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class M1FlowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private OrderService orderService;

    @Autowired
    private OrderRepository orderRepository;

    @Test
    void fullPurchaseFlow() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant = login("merchant", "Merchant@123");

        JsonNode product = firstProductWithStock();
        long productId = product.path("id").asLong();
        JsonNode sku = firstSkuWithStock(product, 2);
        long skuId = sku.path("id").asLong();
        int stockBefore = sku.path("stock").asInt();

        JsonNode address = getJson("/api/addresses", consumer).path("data").get(0);
        long addressId = address.path("id").asLong();

        MvcResult added = postJson("/api/cart", Map.of("skuId", skuId, "quantity", 1), consumer);
        assertEquals(200, added.getResponse().getStatus());

        String requestId = "flow-" + System.nanoTime();
        JsonNode order = createOrder(consumer, addressId, skuId, requestId);
        String orderNo = order.path("orderNo").asText();
        assertEquals("PENDING_PAYMENT", order.path("status").asText());

        JsonNode failed = read(postJson("/api/orders/" + orderNo + "/pay",
                Map.of("result", "FAILURE"), consumer)).path("data");
        assertEquals("PENDING_PAYMENT", failed.path("status").asText());

        JsonNode paid = read(postJson("/api/orders/" + orderNo + "/pay",
                Map.of("result", "SUCCESS"), consumer)).path("data");
        assertEquals("PENDING_SHIPMENT", paid.path("status").asText());

        JsonNode productAfterPay = getJson("/api/products/" + productId, null).path("data");
        int stockAfterPay = findSku(productAfterPay, skuId).path("stock").asInt();
        assertEquals(stockBefore - 1, stockAfterPay, "支付应扣减库存");

        // 重复支付必须幂等，不重复扣库存
        read(postJson("/api/orders/" + orderNo + "/pay", Map.of("result", "SUCCESS"), consumer));
        JsonNode productAfterRepeatPay = getJson("/api/products/" + productId, null).path("data");
        assertEquals(stockAfterPay, findSku(productAfterRepeatPay, skuId).path("stock").asInt());

        JsonNode merchantOrders = getJson("/api/merchant/orders", merchant)
                .path("data").path("items");
        assertTrue(containsOrder(merchantOrders, orderNo), "商家应能看到本店订单");

        JsonNode shipped = read(postJson("/api/merchant/orders/" + orderNo + "/ship",
                Map.of("logisticsCompany", "顺丰速运", "logisticsNo", "SF-M1-TEST"), merchant)).path("data");
        assertEquals("PENDING_RECEIPT", shipped.path("status").asText());

        JsonNode completed = read(postJson("/api/orders/" + orderNo + "/confirm",
                Map.of(), consumer)).path("data");
        assertEquals("COMPLETED", completed.path("status").asText());

        JsonNode detail = getJson("/api/orders/" + orderNo, consumer).path("data");
        assertEquals("COMPLETED", detail.path("status").asText());
        assertEquals(detail.path("totalCents").asLong(), detail.path("items").get(0).path("subtotalCents").asLong());

        mockMvc.perform(get("/api/merchant/orders").session(consumer))
                .andExpect(status().isForbidden());
    }

    @Test
    void duplicateClientRequestIdReturnsSameOrder() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        JsonNode product = firstProductWithStock();
        JsonNode sku = firstSkuWithStock(product, 1);
        long addressId = getJson("/api/addresses", consumer)
                .path("data").get(0).path("id").asLong();

        String requestId = "dup-" + System.nanoTime();
        JsonNode first = createOrder(consumer, addressId, sku.path("id").asLong(), requestId);
        JsonNode second = createOrder(consumer, addressId, sku.path("id").asLong(), requestId);
        assertEquals(first.path("orderNo").asText(), second.path("orderNo").asText());
    }

    @Test
    void cancelledOrderCannotBePaid() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        JsonNode product = firstProductWithStock();
        JsonNode sku = firstSkuWithStock(product, 1);
        long addressId = getJson("/api/addresses", consumer)
                .path("data").get(0).path("id").asLong();

        JsonNode order = createOrder(consumer, addressId, sku.path("id").asLong(), "cancel-" + System.nanoTime());
        String orderNo = order.path("orderNo").asText();

        JsonNode cancelled = read(postJson("/api/orders/" + orderNo + "/cancel", Map.of(), consumer)).path("data");
        assertEquals("CANCELLED", cancelled.path("status").asText());

        MvcResult pay = postJson("/api/orders/" + orderNo + "/pay", Map.of("result", "SUCCESS"), consumer);
        assertEquals(400, pay.getResponse().getStatus());
    }

    @Test
    void soldOutSkuCannotBeAddedToCart() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        JsonNode product = getJson("/api/products/2", null).path("data");
        JsonNode soldOut = null;
        for (JsonNode sku : product.path("skus")) {
            if (sku.path("stock").asInt() == 0) {
                soldOut = sku;
                break;
            }
        }
        assertNotNull(soldOut, "种子数据应包含一个 0 库存 SKU");

        MvcResult result = postJson("/api/cart",
                Map.of("skuId", soldOut.path("id").asLong(), "quantity", 1), consumer);
        assertEquals(400, result.getResponse().getStatus());
    }

    @Test
    void consumerCanCreateAddressAndUpdateProfile() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        int before = getJson("/api/addresses", consumer).path("data").size();

        MvcResult created = postJson("/api/addresses", Map.of(
                "receiver", "测试收货人",
                "phone", "13900003333",
                "addressLine", "测试地址 1 号",
                "isDefault", true
        ), consumer);
        assertEquals(200, created.getResponse().getStatus());
        JsonNode address = read(created).path("data");
        assertEquals("测试收货人", address.path("receiver").asText());
        assertTrue(address.path("isDefault").asBoolean());
        assertEquals(before + 1, getJson("/api/addresses", consumer).path("data").size());

        MvcResult updated = putJson("/api/profile", Map.of("nickname", "新昵称"), consumer);
        assertEquals(200, updated.getResponse().getStatus());
        assertEquals("新昵称", getJson("/api/profile", consumer).path("data").path("nickname").asText());
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void expiredUnpaidOrderIsCancelled() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        JsonNode product = firstProductWithStock();
        JsonNode sku = firstSkuWithStock(product, 1);
        long addressId = getJson("/api/addresses", consumer)
                .path("data").get(0).path("id").asLong();

        JsonNode order = createOrder(consumer, addressId, sku.path("id").asLong(),
                "timeout-cancel-" + System.nanoTime());
        String orderNo = order.path("orderNo").asText();

        Order entity = orderRepository.findByOrderNo(orderNo).orElseThrow();
        entity.setCancelDeadline(LocalDateTime.now().minusMinutes(1));
        orderRepository.saveAndFlush(entity);

        assertTrue(orderService.cancelExpiredOrders(LocalDateTime.now()) >= 1);
        JsonNode detail = getJson("/api/orders/" + orderNo, consumer).path("data");
        assertEquals("CANCELLED", detail.path("status").asText());
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void expiredShippedOrderIsAutoConfirmed() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant = login("merchant", "Merchant@123");
        JsonNode product = firstProductWithStock();
        JsonNode sku = firstSkuWithStock(product, 1);
        long addressId = getJson("/api/addresses", consumer)
                .path("data").get(0).path("id").asLong();

        JsonNode order = createOrder(consumer, addressId, sku.path("id").asLong(),
                "timeout-complete-" + System.nanoTime());
        String orderNo = order.path("orderNo").asText();
        read(postJson("/api/orders/" + orderNo + "/pay", Map.of("result", "SUCCESS"), consumer));
        read(postJson("/api/merchant/orders/" + orderNo + "/ship",
                Map.of("logisticsCompany", "顺丰速运", "logisticsNo", "SF-AUTO"), merchant));

        Order entity = orderRepository.findByOrderNo(orderNo).orElseThrow();
        entity.setAutoConfirmDeadline(LocalDateTime.now().minusMinutes(1));
        orderRepository.saveAndFlush(entity);

        assertTrue(orderService.autoConfirmExpiredOrders(LocalDateTime.now()) >= 1);
        JsonNode detail = getJson("/api/orders/" + orderNo, consumer).path("data");
        assertEquals("COMPLETED", detail.path("status").asText());
    }

    @Test
    void demoTimeoutEndpointIsAdminOnly() throws Exception {
        MockHttpSession admin = login("admin", "Admin@123");
        MvcResult adminCall = postJson("/api/demo/timeouts/run", Map.of(), admin);
        assertEquals(200, adminCall.getResponse().getStatus());

        MockHttpSession consumer = login("consumer", "Consumer@123");
        MvcResult consumerCall = postJson("/api/demo/timeouts/run", Map.of(), consumer);
        assertEquals(403, consumerCall.getResponse().getStatus());
    }

    @Test
    void consumerCanRegister() throws Exception {
        String username = "reg_" + (System.nanoTime() % 10_000_000L);
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", username,
                                "password", "Register@123",
                                "nickname", "注册测试",
                                "phone", "13900002222"))))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode data = read(result).path("data");
        assertEquals(username, data.path("username").asText());
        assertEquals("CONSUMER", data.path("role").asText());
    }

    private MockHttpSession login(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", username,
                                "password", password))))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);
        assertNotNull(session);
        return session;
    }

    private JsonNode createOrder(MockHttpSession session, long addressId, long skuId,
                                 String requestId) throws Exception {
        MvcResult result = postJson("/api/orders", Map.of(
                "addressId", addressId,
                "items", List.of(Map.of("skuId", skuId, "quantity", 1)),
                "clientRequestId", requestId
        ), session);
        assertEquals(200, result.getResponse().getStatus(),
                result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        return read(result).path("data");
    }

    private JsonNode firstProductWithStock() throws Exception {
        JsonNode items = getJson("/api/products?size=50", null)
                .path("data").path("items");
        assertTrue(items.size() > 0);
        for (JsonNode summary : items) {
            JsonNode detail = getJson("/api/products/" + summary.path("id").asLong(), null)
                    .path("data");
            for (JsonNode sku : detail.path("skus")) {
                if (sku.path("stock").asInt() >= 2) {
                    return detail;
                }
            }
        }
        fail("没有库存足够的商品");
        return null;
    }

    private JsonNode firstSkuWithStock(JsonNode product, int minStock) {
        for (JsonNode sku : product.path("skus")) {
            if (sku.path("stock").asInt() >= minStock) {
                return sku;
            }
        }
        fail("商品没有库存足够的 SKU");
        return null;
    }

    private JsonNode findSku(JsonNode product, long skuId) {
        for (JsonNode sku : product.path("skus")) {
            if (sku.path("id").asLong() == skuId) {
                return sku;
            }
        }
        fail("找不到 SKU " + skuId);
        return null;
    }

    private boolean containsOrder(JsonNode orders, String orderNo) {
        for (JsonNode order : orders) {
            if (orderNo.equals(order.path("orderNo").asText())) {
                return true;
            }
        }
        return false;
    }

    private JsonNode getJson(String url, MockHttpSession session) throws Exception {
        MockHttpServletRequestBuilder builder = get(url);
        if (session != null) {
            builder.session(session);
        }
        return read(mockMvc.perform(builder).andReturn());
    }

    private MvcResult putJson(String url, Object body, MockHttpSession session) throws Exception {
        MockHttpServletRequestBuilder builder = put(url)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body));
        if (session != null) {
            builder.session(session);
        }
        return mockMvc.perform(builder).andReturn();
    }

    private MvcResult postJson(String url, Object body, MockHttpSession session) throws Exception {
        MockHttpServletRequestBuilder builder = post(url)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body));
        if (session != null) {
            builder.session(session);
        }
        return mockMvc.perform(builder).andReturn();
    }

    private JsonNode read(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }
}
