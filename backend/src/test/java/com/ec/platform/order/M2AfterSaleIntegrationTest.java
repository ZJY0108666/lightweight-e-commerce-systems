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
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class M2AfterSaleIntegrationTest {

    private static final long PRODUCT_ID = 1L;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AfterSaleRepository afterSaleRepository;

    @Autowired
    private AfterSaleService afterSaleService;

    @Test
    void onlyRefundFromPendingShipmentRestoresStock() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant = login("merchant", "Merchant@123");
        long addressId = addressId(consumer);
        long skuId = mainSkuId();
        int before = stock(skuId);

        String orderNo = createPaidOrder(consumer, addressId, skuId, "only");
        assertEquals(before - 1, stock(skuId), "支付应扣库存");

        JsonNode afterSale = apply(consumer, orderNo, "ONLY_REFUND");
        assertEquals("PENDING_MERCHANT_REVIEW", afterSale.path("status").asText());
        assertEquals("AFTER_SALE", orderStatus(consumer, orderNo));

        JsonNode approved = read(postJson(
                "/api/merchant/after-sales/" + afterSale.path("afterSaleNo").asText() + "/approve",
                Map.of(), merchant)).path("data");
        assertEquals("REFUNDING", approved.path("status").asText());

        JsonNode completed = read(postJson(
                "/api/merchant/after-sales/" + afterSale.path("afterSaleNo").asText() + "/complete-refund",
                Map.of(), merchant)).path("data");
        assertEquals("COMPLETED", completed.path("status").asText());
        assertEquals("REFUNDED", orderStatus(consumer, orderNo));
        assertEquals(before, stock(skuId), "仅退款（待发货）应回补库存");
    }

    @Test
    void returnRefundFlowRestoresStock() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant = login("merchant", "Merchant@123");
        long addressId = addressId(consumer);
        long skuId = mainSkuId();
        int before = stock(skuId);

        String orderNo = completeOrder(consumer, merchant, addressId, skuId, "return");
        JsonNode afterSale = apply(consumer, orderNo, "RETURN_REFUND");
        String afterSaleNo = afterSale.path("afterSaleNo").asText();

        JsonNode approved = read(postJson(
                "/api/merchant/after-sales/" + afterSaleNo + "/approve", Map.of(), merchant)).path("data");
        assertEquals("PENDING_BUYER_RETURN", approved.path("status").asText());
        assertFalse(approved.path("returnAddress").asText().isBlank());

        JsonNode returned = read(postJson(
                "/api/after-sales/" + afterSaleNo + "/return-logistics",
                Map.of("logisticsCompany", "中通", "logisticsNo", "ZT-TEST"), consumer)).path("data");
        assertEquals("PENDING_MERCHANT_RECEIPT", returned.path("status").asText());

        JsonNode received = read(postJson(
                "/api/merchant/after-sales/" + afterSaleNo + "/receive", Map.of(), merchant)).path("data");
        assertEquals("REFUNDING", received.path("status").asText());

        read(postJson("/api/merchant/after-sales/" + afterSaleNo + "/complete-refund",
                Map.of(), merchant));
        assertEquals("REFUNDED", orderStatus(consumer, orderNo));
        assertEquals(before, stock(skuId), "退货退款完成后应回补库存");
    }

    @Test
    void exchangeFlowDeductsReplacementStock() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant = login("merchant", "Merchant@123");
        long addressId = addressId(consumer);
        long originalSku = mainSkuId();
        long replacementSku = altSkuId();
        int originalBefore = stock(originalSku);
        int replacementBefore = stock(replacementSku);

        String orderNo = completeOrder(consumer, merchant, addressId, originalSku, "exchange");
        JsonNode afterSale = apply(consumer, orderNo, "EXCHANGE");
        String afterSaleNo = afterSale.path("afterSaleNo").asText();

        read(postJson("/api/merchant/after-sales/" + afterSaleNo + "/approve",
                Map.of(), merchant));
        read(postJson("/api/after-sales/" + afterSaleNo + "/return-logistics",
                Map.of("logisticsCompany", "圆通", "logisticsNo", "YT-TEST"), consumer));
        JsonNode received = read(postJson(
                "/api/merchant/after-sales/" + afterSaleNo + "/receive", Map.of(), merchant)).path("data");
        assertEquals("PENDING_RESHIP", received.path("status").asText());

        JsonNode options = read(mockMvc.perform(
                get("/api/merchant/after-sales/" + afterSaleNo + "/exchange-skus").session(merchant))
                .andReturn()).path("data");
        boolean hasReplacement = false;
        for (JsonNode option : options) {
            if (option.path("id").asLong() == replacementSku) {
                hasReplacement = true;
            }
        }
        assertTrue(hasReplacement);

        JsonNode reshipped = read(postJson(
                "/api/merchant/after-sales/" + afterSaleNo + "/reship",
                Map.of("exchangeSkuId", replacementSku, "quantity", 1,
                        "logisticsCompany", "顺丰速运", "logisticsNo", "SF-TEST"),
                merchant)).path("data");
        assertEquals("COMPLETED", reshipped.path("status").asText());
        assertEquals("COMPLETED", orderStatus(consumer, orderNo));
        assertEquals(originalBefore - 1, stock(originalSku), "换货不自动回补原 SKU");
        assertEquals(replacementBefore - 1, stock(replacementSku), "补发应扣换出 SKU 库存");
    }

    @Test
    void rejectAndCancelReturnOrderToPreviousStatus() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant = login("merchant", "Merchant@123");
        long addressId = addressId(consumer);
        long skuId = mainSkuId();

        String rejectOrder = createPaidOrder(consumer, addressId, skuId, "reject");
        JsonNode rejectedSale = apply(consumer, rejectOrder, "ONLY_REFUND");
        JsonNode rejected = read(postJson(
                "/api/merchant/after-sales/" + rejectedSale.path("afterSaleNo").asText() + "/reject",
                Map.of("reason", "商品已出库"), merchant)).path("data");
        assertEquals("REJECTED", rejected.path("status").asText());
        assertEquals("PENDING_SHIPMENT", orderStatus(consumer, rejectOrder));

        String cancelOrder = createPaidOrder(consumer, addressId, skuId, "cancel");
        JsonNode cancelSale = apply(consumer, cancelOrder, "ONLY_REFUND");
        JsonNode cancelled = read(postJson(
                "/api/after-sales/" + cancelSale.path("afterSaleNo").asText() + "/cancel",
                Map.of(), consumer)).path("data");
        assertEquals("CLOSED", cancelled.path("status").asText());
        assertEquals("PENDING_SHIPMENT", orderStatus(consumer, cancelOrder));
    }

    @Test
    void pendingReceiptCannotApplyAndDuplicateIsBlocked() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant = login("merchant", "Merchant@123");
        long addressId = addressId(consumer);
        long skuId = mainSkuId();

        String orderNo = createPaidOrder(consumer, addressId, skuId, "receipt");
        read(postJson("/api/merchant/orders/" + orderNo + "/ship",
                Map.of("logisticsCompany", "顺丰速运", "logisticsNo", "SF-TEST"), merchant));
        assertEquals("PENDING_RECEIPT", orderStatus(consumer, orderNo));

        MvcResult pendingReceipt = postJson("/api/orders/" + orderNo + "/after-sales",
                Map.of("type", "ONLY_REFUND", "reason", "待收货不应开放"), consumer);
        assertEquals(400, pendingReceipt.getResponse().getStatus());

        read(postJson("/api/orders/" + orderNo + "/confirm", Map.of(), consumer));
        apply(consumer, orderNo, "ONLY_REFUND");
        MvcResult duplicate = postJson("/api/orders/" + orderNo + "/after-sales",
                Map.of("type", "ONLY_REFUND", "reason", "重复"), consumer);
        assertEquals(400, duplicate.getResponse().getStatus());
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void autoApproveExpiredOnlyRefund() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        long addressId = addressId(consumer);
        String orderNo = createPaidOrder(consumer, addressId, mainSkuId(), "auto-approve");
        JsonNode afterSale = apply(consumer, orderNo, "ONLY_REFUND");

        AfterSale entity = afterSaleRepository.findByAfterSaleNo(afterSale.path("afterSaleNo").asText())
                .orElseThrow();
        entity.setReviewDeadline(LocalDateTime.now().minusMinutes(1));
        afterSaleRepository.saveAndFlush(entity);

        assertTrue(afterSaleService.autoApproveExpired(LocalDateTime.now()) >= 1);
        assertEquals("REFUNDING", afterSaleRepository
                .findByAfterSaleNo(entity.getAfterSaleNo()).orElseThrow().getStatus().name());
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void expiredReturnClosesAndRestoresOrderStatus() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant = login("merchant", "Merchant@123");
        long addressId = addressId(consumer);
        String orderNo = completeOrder(consumer, merchant, addressId, mainSkuId(), "return-timeout");
        JsonNode afterSale = apply(consumer, orderNo, "RETURN_REFUND");
        String afterSaleNo = afterSale.path("afterSaleNo").asText();
        read(postJson("/api/merchant/after-sales/" + afterSaleNo + "/approve", Map.of(), merchant));

        AfterSale entity = afterSaleRepository.findByAfterSaleNo(afterSaleNo).orElseThrow();
        entity.setReturnDeadline(LocalDateTime.now().minusMinutes(1));
        afterSaleRepository.saveAndFlush(entity);

        assertTrue(afterSaleService.closeExpiredReturns(LocalDateTime.now()) >= 1);
        assertEquals("CLOSED", afterSaleRepository.findByAfterSaleNo(afterSaleNo)
                .orElseThrow().getStatus().name());
        assertEquals("COMPLETED", orderStatus(consumer, orderNo));
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void autoConfirmExpiredReceiptMovesToRefunding() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant = login("merchant", "Merchant@123");
        long addressId = addressId(consumer);
        long skuId = mainSkuId();
        int before = stock(skuId);
        String orderNo = completeOrder(consumer, merchant, addressId, skuId, "receipt-timeout");
        JsonNode afterSale = apply(consumer, orderNo, "RETURN_REFUND");
        String afterSaleNo = afterSale.path("afterSaleNo").asText();
        read(postJson("/api/merchant/after-sales/" + afterSaleNo + "/approve", Map.of(), merchant));
        read(postJson("/api/after-sales/" + afterSaleNo + "/return-logistics",
                Map.of("logisticsCompany", "中通", "logisticsNo", "ZT-AUTO"), consumer));

        AfterSale entity = afterSaleRepository.findByAfterSaleNo(afterSaleNo).orElseThrow();
        entity.setReceiptDeadline(LocalDateTime.now().minusMinutes(1));
        afterSaleRepository.saveAndFlush(entity);

        assertTrue(afterSaleService.autoConfirmExpiredReceipts(LocalDateTime.now()) >= 1);
        assertEquals("REFUNDING", afterSaleRepository.findByAfterSaleNo(afterSaleNo)
                .orElseThrow().getStatus().name());
        read(postJson("/api/merchant/after-sales/" + afterSaleNo + "/complete-refund",
                Map.of(), merchant));
        assertEquals("REFUNDED", orderStatus(consumer, orderNo));
        assertEquals(before, stock(skuId));
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void exchangeReshipReminderSetsFlag() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant = login("merchant", "Merchant@123");
        long addressId = addressId(consumer);
        String orderNo = completeOrder(consumer, merchant, addressId, mainSkuId(), "remind");
        JsonNode afterSale = apply(consumer, orderNo, "EXCHANGE");
        String afterSaleNo = afterSale.path("afterSaleNo").asText();
        read(postJson("/api/merchant/after-sales/" + afterSaleNo + "/approve", Map.of(), merchant));
        read(postJson("/api/after-sales/" + afterSaleNo + "/return-logistics",
                Map.of("logisticsCompany", "圆通", "logisticsNo", "YT-REMIND"), consumer));
        read(postJson("/api/merchant/after-sales/" + afterSaleNo + "/receive", Map.of(), merchant));

        AfterSale entity = afterSaleRepository.findByAfterSaleNo(afterSaleNo).orElseThrow();
        entity.setReshipRemindAt(LocalDateTime.now().minusMinutes(1));
        afterSaleRepository.saveAndFlush(entity);

        assertTrue(afterSaleService.remindExpiredReships(LocalDateTime.now()) >= 1);
        assertTrue(afterSaleRepository.findByAfterSaleNo(afterSaleNo).orElseThrow().isReshipReminded());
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

    private long addressId(MockHttpSession consumer) throws Exception {
        return getJson("/api/addresses", consumer).path("data").get(0).path("id").asLong();
    }

    private long mainSkuId() throws Exception {
        JsonNode product = getJson("/api/products/" + PRODUCT_ID, null).path("data");
        for (JsonNode sku : product.path("skus")) {
            if (sku.path("stock").asInt() >= 5) {
                return sku.path("id").asLong();
            }
        }
        fail("no main sku with stock");
        return 0;
    }

    private long altSkuId() throws Exception {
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

    private int stock(long skuId) throws Exception {
        JsonNode product = getJson("/api/products/" + PRODUCT_ID, null).path("data");
        for (JsonNode sku : product.path("skus")) {
            if (sku.path("id").asLong() == skuId) {
                return sku.path("stock").asInt();
            }
        }
        fail("sku not found");
        return 0;
    }

    private String createPaidOrder(MockHttpSession consumer, long addressId, long skuId,
                                   String tag) throws Exception {
        JsonNode order = read(postJson("/api/orders", Map.of(
                "addressId", addressId,
                "items", java.util.List.of(Map.of("skuId", skuId, "quantity", 1)),
                "clientRequestId", "m2-" + tag + "-" + System.nanoTime()
        ), consumer)).path("data");
        String orderNo = order.path("orderNo").asText();
        JsonNode paid = read(postJson("/api/orders/" + orderNo + "/pay",
                Map.of("result", "SUCCESS"), consumer)).path("data");
        assertEquals("PENDING_SHIPMENT", paid.path("status").asText());
        return orderNo;
    }

    private String completeOrder(MockHttpSession consumer, MockHttpSession merchant,
                                 long addressId, long skuId, String tag) throws Exception {
        String orderNo = createPaidOrder(consumer, addressId, skuId, tag);
        read(postJson("/api/merchant/orders/" + orderNo + "/ship",
                Map.of("logisticsCompany", "顺丰速运", "logisticsNo", "SF-" + tag), merchant));
        read(postJson("/api/orders/" + orderNo + "/confirm", Map.of(), consumer));
        return orderNo;
    }

    private JsonNode apply(MockHttpSession consumer, String orderNo, String type) throws Exception {
        MvcResult result = postJson("/api/orders/" + orderNo + "/after-sales",
                Map.of("type", type, "reason", "M2 测试原因"), consumer);
        assertEquals(200, result.getResponse().getStatus(),
                result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        return read(result).path("data");
    }

    private String orderStatus(MockHttpSession consumer, String orderNo) throws Exception {
        return getJson("/api/orders/" + orderNo, consumer).path("data").path("status").asText();
    }

    private JsonNode getJson(String url, MockHttpSession session) throws Exception {
        MockHttpServletRequestBuilder builder = get(url);
        if (session != null) {
            builder.session(session);
        }
        return read(mockMvc.perform(builder).andReturn());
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
