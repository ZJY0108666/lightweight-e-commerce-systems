package com.ec.platform.p0;

import com.ec.platform.catalog.Shop;
import com.ec.platform.catalog.ShopRepository;
import com.ec.platform.catalog.ShopStatus;
import com.ec.platform.catalog.Sku;
import com.ec.platform.catalog.SkuRepository;
import com.ec.platform.m3.M3TestSupport;
import com.ec.platform.message.MessageRepository;
import com.ec.platform.order.AfterSale;
import com.ec.platform.order.AfterSaleRepository;
import com.ec.platform.order.AfterSaleService;
import com.ec.platform.pickup.PickupSlotDto;
import com.ec.platform.pickup.PickupSlotService;
import com.ec.platform.stock.StockChangeSource;
import com.ec.platform.stock.StockLog;
import com.ec.platform.stock.StockLogRepository;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class P0HardeningIntegrationTest extends M3TestSupport {

    @Autowired
    private SkuRepository skuRepository;

    @Autowired
    private StockLogRepository stockLogRepository;

    @Autowired
    private ShopRepository shopRepository;

    @Autowired
    private AfterSaleRepository afterSaleRepository;

    @Autowired
    private AfterSaleService afterSaleService;

    @Autowired
    private PickupSlotService pickupSlotService;

    @Autowired
    private MessageRepository messageRepository;

    @Test
    void multiSkuOrderPayRecordsAccurateStockLogs() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        long addrId = addressId(consumer);
        long skuA = mainSkuId();
        long skuB = altSkuId();
        int beforeA = skuRepository.findById(skuA).orElseThrow().getStock();
        int beforeB = skuRepository.findById(skuB).orElseThrow().getStock();

        // Pass SKUs in descending order to verify ascending skuId locking & accurate StockLog
        long high = Math.max(skuA, skuB);
        long low = Math.min(skuA, skuB);
        JsonNode order = postOk("/api/orders", Map.of(
                "addressId", addrId,
                "items", List.of(
                        Map.of("skuId", high, "quantity", 2),
                        Map.of("skuId", low, "quantity", 1)
                ),
                "clientRequestId", "p0-multi-sku-" + System.nanoTime()
        ), consumer).path("data");
        String orderNo = order.path("orderNo").asText();

        postOk("/api/orders/" + orderNo + "/pay", Map.of("result", "SUCCESS"), consumer);

        int afterA = skuRepository.findById(skuA).orElseThrow().getStock();
        int afterB = skuRepository.findById(skuB).orElseThrow().getStock();
        assertEquals(beforeA - (skuA == high ? 2 : 1), afterA);
        assertEquals(beforeB - (skuB == high ? 2 : 1), afterB);

        List<StockLog> logs = stockLogRepository.findByShopIdOrderByCreatedAtDesc(1L, PageRequest.of(0, 10))
                .getContent().stream()
                .filter(log -> log.getSource() == StockChangeSource.ORDER_PAY
                        && log.getReason().contains(orderNo))
                .toList();
        assertEquals(2, logs.size());
        for (StockLog log : logs) {
            if (log.getSkuId().equals(skuA)) {
                assertEquals(beforeA, log.getBeforeStock());
                assertEquals(afterA, log.getAfterStock());
            } else {
                assertEquals(beforeB, log.getBeforeStock());
                assertEquals(afterB, log.getAfterStock());
            }
        }
    }

    @Test
    void refundReleasesDailyMenuSoldCount() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant = login("merchant", "Merchant@123");
        long addrId = addressId(consumer);

        JsonNode menuBefore = getJson("/api/shops/1/daily-menu", null).path("data");
        JsonNode firstItem = menuBefore.path("items").get(0);
        long spuId = firstItem.path("spuId").asLong();
        long skuId = firstItem.path("defaultSkuId").asLong();
        int remainingBefore = firstItem.path("remaining").asInt();

        String orderNo = createPaidOrder(consumer, addrId, skuId, "p0-menu-release");
        JsonNode menuAfterPay = getJson("/api/shops/1/daily-menu", null).path("data");
        int remainingAfterPay = itemRemaining(menuAfterPay, spuId);
        assertEquals(remainingBefore - 1, remainingAfterPay);

        JsonNode afterSale = postOk("/api/orders/" + orderNo + "/after-sales", Map.of(
                "type", "ONLY_REFUND",
                "reason", "测试退款释放今日菜单配额"
        ), consumer).path("data");
        String afterSaleNo = afterSale.path("afterSaleNo").asText();

        postOk("/api/merchant/after-sales/" + afterSaleNo + "/approve", Map.of(), merchant);
        postOk("/api/merchant/after-sales/" + afterSaleNo + "/complete-refund", Map.of(), merchant);

        JsonNode menuAfterRefund = getJson("/api/shops/1/daily-menu", null).path("data");
        assertEquals(remainingBefore, itemRemaining(menuAfterRefund, spuId));
    }

    @Test
    void disabledShopAllowsBuyerAfterSaleOnPaidOrder() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant2 = login("merchant2", "Merchant@123");
        MockHttpSession admin = login("admin", "Admin@123");
        long addrId = addressId(consumer);

        JsonNode shops = getJson("/api/shops", null).path("data");
        long shop2 = shops.get(1).path("id").asLong();
        long product2Id = getJson("/api/shops/" + shop2 + "/products?size=1", null)
                .path("data").path("items").get(0).path("id").asLong();
        long sku2Id = getJson("/api/shops/" + shop2 + "/products/" + product2Id, null)
                .path("data").path("skus").get(0).path("id").asLong();

        String orderNo = completeOrder(consumer, merchant2, addrId, sku2Id, "p0-disabled-shop-as");

        // Now shop2 has no open orders and can be disabled
        postOk("/api/admin/shops/" + shop2 + "/status",
                Map.of("status", "DISABLED", "reason", "P0停用售后测试"), admin);

        // Buyer must still be able to apply for after-sale on completed paid order
        JsonNode afterSale = postOk("/api/orders/" + orderNo + "/after-sales", Map.of(
                "type", "ONLY_REFUND",
                "reason", "店铺停用后申请售后退款"
        ), consumer).path("data");
        assertEquals("PENDING_MERCHANT_REVIEW", afterSale.path("status").asText());

        // Restore shop2 status
        postOk("/api/admin/shops/" + shop2 + "/status",
                Map.of("status", "ACTIVE", "reason", "恢复"), admin);
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void autoApproveExpiredWithoutReturnAddressUsesFallbackAndNotifiesMerchant() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant2 = login("merchant2", "Merchant@123");
        long addrId = addressId(consumer);

        Shop shop2 = shopRepository.findById(2L).orElseThrow();
        String originalReturnAddress = shop2.getReturnAddress();
        try {
            long product2Id = getJson("/api/shops/2/products?size=1", null)
                    .path("data").path("items").get(0).path("id").asLong();
            long sku2Id = getJson("/api/shops/2/products/" + product2Id, null)
                    .path("data").path("skus").get(0).path("id").asLong();
            String orderNo = completeOrder(consumer, merchant2, addrId, sku2Id, "p0-no-ret-addr");

            JsonNode afterSale = postOk("/api/orders/" + orderNo + "/after-sales", Map.of(
                    "type", "RETURN_REFUND",
                    "reason", "测试无退货地址兜底"
            ), consumer).path("data");
            String afterSaleNo = afterSale.path("afterSaleNo").asText();

            shop2.setReturnAddress(null);
            shopRepository.saveAndFlush(shop2);

            AfterSale entity = afterSaleRepository.findByAfterSaleNo(afterSaleNo).orElseThrow();
            entity.setReviewDeadline(LocalDateTime.now().minusMinutes(1));
            afterSaleRepository.saveAndFlush(entity);

            assertTrue(afterSaleService.autoApproveExpired(LocalDateTime.now()) >= 1);

            AfterSale updated = afterSaleRepository.findByAfterSaleNo(afterSaleNo).orElseThrow();
            assertEquals("PENDING_BUYER_RETURN", updated.getStatus().name());
            assertNotNull(updated.getReturnAddress());
            assertTrue(updated.getReturnAddress().contains("商家暂未配置退货地址"));
            assertTrue(messageRepository.findAll().stream()
                    .anyMatch(msg -> msg.getTitle().contains("请尽快配置店铺退货地址")
                            && msg.getContent().contains(afterSaleNo)));
        } finally {
            shop2.setReturnAddress(originalReturnAddress);
            shopRepository.saveAndFlush(shop2);
        }
    }

    @Test
    void pickupSlotsForDateIncludesPendingPaymentOrders() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        long addrId = addressId(consumer);
        LocalDate today = LocalDate.now();
        String slot = "11:30-12:00";

        int bookedBefore = pickupSlotService.slotsForDate(1L, today).stream()
                .filter(s -> s.slot().equals(slot))
                .findFirst().orElseThrow().booked();

        JsonNode created = postOk("/api/orders", Map.of(
                "addressId", addrId,
                "fulfillmentType", "PICKUP",
                "pickupSlot", slot,
                "items", List.of(Map.of("skuId", mainSkuId(), "quantity", 2)),
                "clientRequestId", "p0-pickup-unpaid-" + System.nanoTime()
        ), consumer).path("data");
        assertEquals("PENDING_PAYMENT", created.path("status").asText());

        PickupSlotDto afterOrder = pickupSlotService.slotsForDate(1L, today).stream()
                .filter(s -> s.slot().equals(slot))
                .findFirst().orElseThrow();
        assertEquals(bookedBefore + 2, afterOrder.booked());
    }

    @Test
    void mealSubscriptionEnforcesMaxQuantityAndMaxActiveCount() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        String today = LocalDate.now().toString();

        // > 5 quantity rejected
        assertEquals(400, postJson("/api/subscriptions", Map.of(
                "spuId", 1,
                "pickupSlot", "11:30-12:00",
                "weekdays", List.of("MON"),
                "startDate", today,
                "quantity", 6
        ), consumer).getResponse().getStatus());

        // Create 3 active subscriptions -> allowed
        long sub1 = postOk("/api/subscriptions", Map.of(
                "spuId", 1, "pickupSlot", "11:30-12:00",
                "weekdays", List.of("MON"), "startDate", today, "quantity", 1
        ), consumer).path("data").path("id").asLong();
        postOk("/api/subscriptions", Map.of(
                "spuId", 1, "pickupSlot", "11:30-12:00",
                "weekdays", List.of("TUE"), "startDate", today, "quantity", 1
        ), consumer);
        postOk("/api/subscriptions", Map.of(
                "spuId", 1, "pickupSlot", "11:30-12:00",
                "weekdays", List.of("WED"), "startDate", today, "quantity", 1
        ), consumer);

        // 4th active subscription -> rejected
        assertEquals(400, postJson("/api/subscriptions", Map.of(
                "spuId", 1, "pickupSlot", "11:30-12:00",
                "weekdays", List.of("THU"), "startDate", today, "quantity", 1
        ), consumer).getResponse().getStatus());

        // Pause sub1 -> create a 3rd active -> resume sub1 must be rejected
        postOk("/api/subscriptions/" + sub1 + "/pause", Map.of(), consumer);
        postOk("/api/subscriptions", Map.of(
                "spuId", 1, "pickupSlot", "11:30-12:00",
                "weekdays", List.of("THU"), "startDate", today, "quantity", 1
        ), consumer);
        assertEquals(400, postJson("/api/subscriptions/" + sub1 + "/resume", Map.of(), consumer)
                .getResponse().getStatus());
    }

    @Test
    void loginTrimsUsernameAndRotatesSessionId() throws Exception {
        MockHttpSession preSession = new MockHttpSession();
        String oldId = preSession.getId();

        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .session(preSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "  consumer  ",
                                "password", "Consumer@123"))))
                .andExpect(status().isOk())
                .andReturn();

        MockHttpSession postSession = (MockHttpSession) result.getRequest().getSession(false);
        assertNotNull(postSession);
        assertNotEquals(oldId, postSession.getId());
    }

    @Test
    void imageUploadRejectsFakePayloadAndAcceptsRealJpegAndWebp() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");

        // Fake JPEG bytes -> 400
        MvcResult fake = mockMvc.perform(multipart("/api/reviews/images")
                        .file(new MockMultipartFile("file", "fake.jpg", "image/jpeg",
                                new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 1, 2, 3}))
                        .session(consumer))
                .andReturn();
        assertEquals(400, fake.getResponse().getStatus(),
                fake.getResponse().getContentAsString(StandardCharsets.UTF_8));

        // Real JPEG -> 200
        ByteArrayOutputStream jpegOut = new ByteArrayOutputStream();
        assertTrue(ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "jpg", jpegOut));
        MvcResult validJpeg = mockMvc.perform(multipart("/api/reviews/images")
                        .file(new MockMultipartFile("file", "real.jpg", "image/jpeg", jpegOut.toByteArray()))
                        .session(consumer))
                .andReturn();
        assertEquals(200, validJpeg.getResponse().getStatus());

        // Valid WebP RIFF/WEBP magic -> 200
        byte[] webpBytes = new byte[]{'R', 'I', 'F', 'F', 12, 0, 0, 0, 'W', 'E', 'B', 'P', 'V', 'P', '8', ' '};
        MvcResult validWebp = mockMvc.perform(multipart("/api/reviews/images")
                        .file(new MockMultipartFile("file", "photo.webp", "image/webp", webpBytes))
                        .session(consumer))
                .andReturn();
        assertEquals(200, validWebp.getResponse().getStatus());
    }

    private int itemRemaining(JsonNode menu, long spuId) {
        for (JsonNode item : menu.path("items")) {
            if (item.path("spuId").asLong() == spuId) {
                return item.path("remaining").asInt();
            }
        }
        fail("SPU not found in menu: " + spuId);
        return -1;
    }
}
