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

class PickupIntegrationTest extends M3TestSupport {

    private static final List<String> ALL_WEEKDAYS =
            List.of("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN");

    @Test
    void subscriptionPickupCodeAndCheckIn() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant = login("merchant", "Merchant@123");
        String today = LocalDate.now().toString();
        createSubscription(consumer, 1, "12:00-12:30", ALL_WEEKDAYS, today, 1);

        JsonNode mine = getJson("/api/pickups/mine?date=" + today, consumer).path("data");
        assertEquals(1, mine.size());
        String code = mine.get(0).path("code").asText();
        assertTrue(code.matches("\\d{6}"));
        assertEquals("READY", mine.get(0).path("status").asText());
        assertEquals("香煎鸡胸藜麦碗", mine.get(0).path("spuTitle").asText());
        assertEquals("轻食小铺", mine.get(0).path("shopName").asText());

        JsonNode merchantList = getJson("/api/merchant/pickups?date=" + today, merchant)
                .path("data");
        assertEquals(1, merchantList.path("pickups").size());
        assertEquals(code, merchantList.path("pickups").get(0).path("code").asText());
        assertEquals(1, merchantList.path("totalPortions").asInt());
        assertEquals(1, merchantList.path("pendingPickups").asInt());
        assertEquals(3, merchantList.path("slots").size());
        assertFalse(merchantList.path("pickups").get(0).path("userNickname").asText().isBlank());

        JsonNode checked = postOk("/api/merchant/pickups/check-in", Map.of(
                "code", code,
                "date", today
        ), merchant).path("data");
        assertEquals("PICKED_UP", checked.path("status").asText());
        assertEquals(1, getJson("/api/merchant/pickups?date=" + today, merchant)
                .path("data").path("pickedPortions").asInt());

        JsonNode after = getJson("/api/pickups/mine?date=" + today, consumer).path("data");
        assertEquals("PICKED_UP", after.get(0).path("status").asText());
        assertEquals(409, postJson("/api/merchant/pickups/check-in", Map.of(
                "code", code,
                "date", today
        ), merchant).getResponse().getStatus());
    }

    @Test
    void capacityBlocksFullSlot() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant = login("merchant", "Merchant@123");
        String today = LocalDate.now().toString();

        putOk("/api/merchant/pickups/slots?date=" + today, Map.of(
                "slots", List.of(
                        Map.of("slot", "11:30-12:00", "capacity", 20),
                        Map.of("slot", "12:00-12:30", "capacity", 1),
                        Map.of("slot", "12:30-13:00", "capacity", 20))
        ), merchant);

        createSubscription(consumer, 1, "12:00-12:30", List.of("MON"), today, 1);
        MvcResultAssertions.assertBadRequest(postJson("/api/subscriptions", Map.of(
                "spuId", 2,
                "pickupSlot", "12:00-12:30",
                "weekdays", List.of("MON"),
                "startDate", today,
                "quantity", 1
        ), consumer));
    }

    @Test
    void pausedSubscriptionDisappearsFromPickups() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        String today = LocalDate.now().toString();
        JsonNode created = createSubscription(consumer, 1, "12:00-12:30", ALL_WEEKDAYS, today, 1);
        long id = created.path("id").asLong();
        JsonNode before = getJson("/api/pickups/mine?date=" + today, consumer).path("data");
        assertEquals(1, before.size());
        String code = before.get(0).path("code").asText();

        postOk("/api/subscriptions/" + id + "/pause", Map.of(), consumer);
        assertEquals(0, getJson("/api/pickups/mine?date=" + today, consumer)
                .path("data").size());

        postOk("/api/subscriptions/" + id + "/resume", Map.of(), consumer);
        JsonNode resumed = getJson("/api/pickups/mine?date=" + today, consumer).path("data");
        assertEquals(1, resumed.size());
        assertEquals(code, resumed.get(0).path("code").asText());
    }

    @Test
    void pickupIsScopedToShopAndMerchant() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant = login("merchant", "Merchant@123");
        MockHttpSession merchant2 = login("merchant2", "Merchant@123");
        String today = LocalDate.now().toString();
        createSubscription(consumer, 1, "12:00-12:30", ALL_WEEKDAYS, today, 1);
        String code = getJson("/api/pickups/mine?date=" + today, consumer)
                .path("data").get(0).path("code").asText();

        JsonNode shop2 = getJson("/api/merchant/pickups?date=" + today, merchant2).path("data");
        assertEquals(0, shop2.path("pickups").size());
        assertEquals(404, postJson("/api/merchant/pickups/check-in", Map.of(
                "code", code,
                "date", today
        ), merchant2).getResponse().getStatus());

        long pickupId = getJson("/api/merchant/pickups?date=" + today, merchant)
                .path("data").path("pickups").get(0).path("id").asLong();
        JsonNode checked = postOk("/api/merchant/pickups/" + pickupId + "/check-in",
                Map.of(), merchant).path("data");
        assertEquals("PICKED_UP", checked.path("status").asText());
        assertFalse(checked.path("pickedUpByName").asText().isBlank());
    }

    @Test
    void slotDefaultsAndValidation() throws Exception {
        MockHttpSession merchant = login("merchant", "Merchant@123");
        String today = LocalDate.now().toString();
        JsonNode defaults = getJson("/api/merchant/pickups?date=" + today, merchant)
                .path("data");
        assertEquals(3, defaults.path("slots").size());
        assertEquals(20, defaults.path("slots").get(0).path("capacity").asInt());

        assertEquals(400, putJson("/api/merchant/pickups/slots", Map.of(
                "slots", List.of(Map.of("slot", "12:00-12:30", "capacity", 0))
        ), merchant).getResponse().getStatus());
        assertEquals(400, putJson("/api/merchant/pickups/slots", Map.of(
                "slots", List.of(Map.of("slot", "10:00-10:30", "capacity", 10))
        ), merchant).getResponse().getStatus());
    }

    private JsonNode createSubscription(MockHttpSession consumer, long spuId, String slot,
                                        List<String> weekdays, String startDate,
                                        int quantity) throws Exception {
        return postOk("/api/subscriptions", Map.of(
                "spuId", spuId,
                "pickupSlot", slot,
                "weekdays", weekdays,
                "startDate", startDate,
                "quantity", quantity
        ), consumer).path("data");
    }

    private static final class MvcResultAssertions {
        private static void assertBadRequest(org.springframework.test.web.servlet.MvcResult result) {
            assertEquals(400, result.getResponse().getStatus());
        }
    }
}
