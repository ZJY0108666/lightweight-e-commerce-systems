package com.ec.platform.pickup;

import com.ec.platform.m3.M3TestSupport;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OrderPickupIntegrationTest extends M3TestSupport {

    @Test
    void dailyMenuOrderCanPickupAndCheckInByCode() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant = login("merchant", "Merchant@123");
        String today = LocalDate.now().toString();
        long addressId = addressId(consumer);

        JsonNode created = createPickupOrder(consumer, addressId, mainSkuId(), 1, "p31-main");
        String orderNo = created.path("orderNo").asText();
        String code = created.path("pickupCode").asText();
        assertEquals("PICKUP", created.path("fulfillmentType").asText());
        assertEquals("PENDING_PAYMENT", created.path("status").asText());
        assertTrue(code.matches("\\d{6}"));

        JsonNode paid = postOk("/api/orders/" + orderNo + "/pay",
                Map.of("result", "SUCCESS"), consumer).path("data");
        assertEquals("PENDING_SHIPMENT", paid.path("status").asText());
        assertEquals("待取餐", paid.path("statusLabel").asText());
        assertEquals(code, paid.path("pickupCode").asText());

        JsonNode mine = getJson("/api/pickups/mine?date=" + today, consumer).path("data");
        JsonNode orderPickup = findOrderPickup(mine);
        assertNotNull(orderPickup);
        assertEquals(code, orderPickup.path("code").asText());
        assertEquals("ORDER", orderPickup.path("source").asText());
        assertEquals("READY", orderPickup.path("status").asText());

        JsonNode merchantList = getJson("/api/merchant/pickups?date=" + today, merchant)
                .path("data");
        JsonNode merchantOrderPickup = findOrderPickup(merchantList.path("pickups"));
        assertNotNull(merchantOrderPickup);
        assertEquals(code, merchantOrderPickup.path("code").asText());
        assertTrue(merchantList.path("totalPortions").asInt() >= 1);

        JsonNode checked = postOk("/api/merchant/pickups/check-in", Map.of(
                "code", code,
                "date", today
        ), merchant).path("data");
        assertEquals("PICKED_UP", checked.path("status").asText());
        assertEquals("ORDER", checked.path("source").asText());

        JsonNode detail = getJson("/api/orders/" + orderNo, consumer).path("data");
        assertEquals("COMPLETED", detail.path("status").asText());
        assertEquals("已完成", detail.path("statusLabel").asText());
        assertFalse(detail.path("pickedUpAt").isNull());
        assertEquals("已取餐", getJson("/api/pickups/mine?date=" + today, consumer)
                .path("data").get(0).path("statusLabel").asText());

        assertEquals(409, postJson("/api/merchant/pickups/check-in", Map.of(
                "code", code,
                "date", today
        ), merchant).getResponse().getStatus());
        assertEquals(400, postJson("/api/merchant/orders/" + orderNo + "/ship", Map.of(
                "logisticsCompany", "顺丰速运",
                "logisticsNo", "SF-P31"
        ), merchant).getResponse().getStatus());
        assertEquals(400, postJson("/api/orders/" + orderNo + "/confirm",
                Map.of(), consumer).getResponse().getStatus());
    }

    @Test
    void pickupOrderConsumesSlotCapacity() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant = login("merchant", "Merchant@123");
        String today = LocalDate.now().toString();
        long addressId = addressId(consumer);
        putOk("/api/merchant/pickups/slots?date=" + today, Map.of(
                "slots", List.of(
                        Map.of("slot", "11:30-12:00", "capacity", 20),
                        Map.of("slot", "12:00-12:30", "capacity", 1),
                        Map.of("slot", "12:30-13:00", "capacity", 20))
        ), merchant);

        createPickupOrder(consumer, addressId, mainSkuId(), 1, "p31-cap-1");
        assertEquals(400, postJson("/api/orders", Map.of(
                "addressId", addressId,
                "fulfillmentType", "PICKUP",
                "pickupSlot", "12:00-12:30",
                "items", List.of(Map.of("skuId", mainSkuId(), "quantity", 1)),
                "clientRequestId", "p31-cap-2-" + System.nanoTime()
        ), consumer).getResponse().getStatus());
    }

    @Test
    void pickupRequiresItemsOnTodaysMenu() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        long addressId = addressId(consumer);
        long teaSkuId = firstSkuId(4);
        assertEquals(400, postJson("/api/orders", Map.of(
                "addressId", addressId,
                "fulfillmentType", "PICKUP",
                "pickupSlot", "12:00-12:30",
                "items", List.of(Map.of("skuId", teaSkuId, "quantity", 1)),
                "clientRequestId", "p31-non-menu-" + System.nanoTime()
        ), consumer).getResponse().getStatus());
    }

    @Test
    void deliveryOrderStaysDeliveryByDefault() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        long addressId = addressId(consumer);
        JsonNode order = postOk("/api/orders", Map.of(
                "addressId", addressId,
                "items", List.of(Map.of("skuId", mainSkuId(), "quantity", 1)),
                "clientRequestId", "p31-delivery-" + System.nanoTime()
        ), consumer).path("data");
        assertEquals("DELIVERY", order.path("fulfillmentType").asText());
        assertTrue(order.path("pickupCode").isNull());
        assertTrue(order.path("pickupSlot").isNull());
    }

    private JsonNode createPickupOrder(MockHttpSession consumer, long addressId, long skuId,
                                       int quantity, String tag) throws Exception {
        return postOk("/api/orders", Map.of(
                "addressId", addressId,
                "fulfillmentType", "PICKUP",
                "pickupSlot", "12:00-12:30",
                "items", List.of(Map.of("skuId", skuId, "quantity", quantity)),
                "clientRequestId", tag + "-" + System.nanoTime()
        ), consumer).path("data");
    }

    private JsonNode findOrderPickup(JsonNode pickups) {
        for (JsonNode pickup : pickups) {
            if ("ORDER".equals(pickup.path("source").asText())) {
                return pickup;
            }
        }
        return null;
    }

    private long firstSkuId(long productId) throws Exception {
        JsonNode product = getJson("/api/products/" + productId, null).path("data");
        return product.path("skus").get(0).path("id").asLong();
    }
}
