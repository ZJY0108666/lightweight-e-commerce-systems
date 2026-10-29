package com.ec.platform.m3;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.fail;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public abstract class M3TestSupport {

    protected static final long PRODUCT_ID = 1L;

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected ObjectMapper objectMapper;

    protected MockHttpSession login(String username, String password) throws Exception {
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

    protected Registered register(String username) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", username,
                                "password", "Passw0rd!",
                                "nickname", "测试" + username))))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);
        JsonNode data = read(result).path("data");
        return new Registered(session, data.path("id").asLong(), username);
    }

    protected long addressId(MockHttpSession consumer) throws Exception {
        JsonNode addresses = getJson("/api/addresses", consumer).path("data");
        if (addresses.isEmpty()) {
            MvcResult result = postJson("/api/addresses", Map.of(
                    "receiver", "测试用户",
                    "phone", "13900001111",
                    "addressLine", "上海市测试路 1 号",
                    "isDefault", true), consumer);
            assertEquals(200, result.getResponse().getStatus());
        }
        return getJson("/api/addresses", consumer).path("data").get(0).path("id").asLong();
    }

    protected long mainSkuId() throws Exception {
        JsonNode product = getJson("/api/products/" + PRODUCT_ID, null).path("data");
        for (JsonNode sku : product.path("skus")) {
            if (sku.path("stock").asInt() >= 5) {
                return sku.path("id").asLong();
            }
        }
        fail("no main sku with stock");
        return 0;
    }

    protected long altSkuId() throws Exception {
        JsonNode product = getJson("/api/products/" + PRODUCT_ID, null).path("data");
        long main = mainSkuId();
        for (JsonNode sku : product.path("skus")) {
            if (sku.path("id").asLong() != main && sku.path("stock").asInt() >= 2) {
                return sku.path("id").asLong();
            }
        }
        fail("no alternate sku with stock");
        return 0;
    }

    protected int stock(long skuId) throws Exception {
        JsonNode product = getJson("/api/products/" + PRODUCT_ID, null).path("data");
        for (JsonNode sku : product.path("skus")) {
            if (sku.path("id").asLong() == skuId) {
                return sku.path("stock").asInt();
            }
        }
        fail("sku not found");
        return 0;
    }

    protected String createPaidOrder(MockHttpSession consumer, long addressId, long skuId,
                                     String tag) throws Exception {
        JsonNode order = postOk("/api/orders", Map.of(
                "addressId", addressId,
                "items", List.of(Map.of("skuId", skuId, "quantity", 1)),
                "clientRequestId", "m3-" + tag + "-" + System.nanoTime()
        ), consumer).path("data");
        String orderNo = order.path("orderNo").asText();
        JsonNode paid = postOk("/api/orders/" + orderNo + "/pay",
                Map.of("result", "SUCCESS"), consumer).path("data");
        assertEquals("PENDING_SHIPMENT", paid.path("status").asText());
        return orderNo;
    }

    protected String completeOrder(MockHttpSession consumer, MockHttpSession merchant,
                                   long addressId, long skuId, String tag) throws Exception {
        String orderNo = createPaidOrder(consumer, addressId, skuId, tag);
        postOk("/api/merchant/orders/" + orderNo + "/ship",
                Map.of("logisticsCompany", "顺丰速运", "logisticsNo", "SF-" + tag), merchant);
        postOk("/api/orders/" + orderNo + "/confirm", Map.of(), consumer);
        return orderNo;
    }

    protected long firstOrderItemId(MockHttpSession consumer, String orderNo) throws Exception {
        return getJson("/api/orders/" + orderNo, consumer)
                .path("data").path("items").get(0).path("id").asLong();
    }

    protected JsonNode submitReview(MockHttpSession consumer, String orderNo,
                                    long orderItemId, int rating, String content) throws Exception {
        return postOk("/api/orders/" + orderNo + "/reviews", Map.of(
                "orderItemId", orderItemId,
                "rating", rating,
                "content", content
        ), consumer).path("data");
    }

    protected JsonNode getJson(String url, MockHttpSession session) throws Exception {
        MockHttpServletRequestBuilder builder = get(url);
        if (session != null) {
            builder.session(session);
        }
        return read(mockMvc.perform(builder).andReturn());
    }

    protected MvcResult getResult(String url, MockHttpSession session) throws Exception {
        MockHttpServletRequestBuilder builder = get(url);
        if (session != null) {
            builder.session(session);
        }
        return mockMvc.perform(builder).andReturn();
    }

    protected MvcResult postJson(String url, Object body, MockHttpSession session) throws Exception {
        MockHttpServletRequestBuilder builder = post(url)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body));
        if (session != null) {
            builder.session(session);
        }
        return mockMvc.perform(builder).andReturn();
    }

    protected JsonNode postOk(String url, Object body, MockHttpSession session) throws Exception {
        MvcResult result = postJson(url, body, session);
        assertEquals(200, result.getResponse().getStatus(),
                result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        return read(result);
    }

    protected MvcResult putJson(String url, Object body, MockHttpSession session) throws Exception {
        MockHttpServletRequestBuilder builder = put(url)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body));
        if (session != null) {
            builder.session(session);
        }
        return mockMvc.perform(builder).andReturn();
    }

    protected JsonNode putOk(String url, Object body, MockHttpSession session) throws Exception {
        MvcResult result = putJson(url, body, session);
        assertEquals(200, result.getResponse().getStatus(),
                result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        return read(result);
    }

    protected JsonNode read(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    protected record Registered(MockHttpSession session, long id, String username) {
    }
}
