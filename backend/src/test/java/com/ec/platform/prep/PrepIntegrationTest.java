package com.ec.platform.prep;

import com.ec.platform.m3.M3TestSupport;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;

class PrepIntegrationTest extends M3TestSupport {

    private static final List<String> ALL_WEEKDAYS =
            List.of("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN");

    @Test
    void prepSummaryCombinesPaidOrdersAndActiveSubscriptions() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant = login("merchant", "Merchant@123");
        String today = LocalDate.now().toString();

        postOk("/api/subscriptions", Map.of(
                "spuId", 1,
                "pickupSlot", "12:00-12:30",
                "weekdays", ALL_WEEKDAYS,
                "startDate", today,
                "quantity", 2
        ), consumer);
        createPaidOrder(consumer, addressId(consumer), mainSkuId(), "prep-summary");

        JsonNode summary = getJson("/api/merchant/prep?date=" + today, merchant).path("data");
        assertEquals(2, summary.path("subscriptionPortions").asInt());
        assertTrue(summary.path("soldCount").asInt() >= 1);
        assertEquals(
                summary.path("subscriptionPortions").asInt() + summary.path("soldCount").asInt(),
                summary.path("totalPortions").asInt());
        assertTrue(summary.path("published").asBoolean());

        JsonNode item = findItem(summary, 1);
        assertNotNull(item);
        assertEquals(2, item.path("subscriptionPortions").asInt());
        assertTrue(item.path("soldCount").asInt() >= 1);
        assertEquals(item.path("soldCount").asInt() + 2, item.path("totalPortions").asInt());
        assertEquals("12:00-12:30", item.path("slots").get(0).path("slot").asText());
        assertEquals(2, item.path("slots").get(0).path("portions").asInt());
    }

    @Test
    void prepSummaryWorksWithoutPublishedMenuForTomorrow() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant = login("merchant", "Merchant@123");
        String today = LocalDate.now().toString();
        String tomorrow = LocalDate.now().plusDays(1).toString();

        postOk("/api/subscriptions", Map.of(
                "spuId", 1,
                "pickupSlot", "11:30-12:00",
                "weekdays", ALL_WEEKDAYS,
                "startDate", today,
                "quantity", 3
        ), consumer);

        JsonNode summary = getJson("/api/merchant/prep?date=" + tomorrow, merchant).path("data");
        assertFalse(summary.path("published").asBoolean());
        assertTrue(summary.path("cutoffAt").isNull());
        assertEquals(3, summary.path("subscriptionPortions").asInt());
        assertEquals(0, summary.path("soldCount").asInt());
        assertEquals(3, summary.path("totalPortions").asInt());

        JsonNode item = findItem(summary, 1);
        assertNotNull(item);
        assertFalse(item.path("onMenu").asBoolean());
        assertEquals(3, item.path("totalPortions").asInt());
    }

    @Test
    void pausingAndCancellingSubscriptionRemovesItFromPrep() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant = login("merchant", "Merchant@123");
        String today = LocalDate.now().toString();

        JsonNode created = postOk("/api/subscriptions", Map.of(
                "spuId", 1,
                "pickupSlot", "12:30-13:00",
                "weekdays", ALL_WEEKDAYS,
                "startDate", today,
                "quantity", 2
        ), consumer).path("data");
        long id = created.path("id").asLong();
        assertEquals(2, getJson("/api/merchant/prep?date=" + today, merchant)
                .path("data").path("subscriptionPortions").asInt());

        postOk("/api/subscriptions/" + id + "/pause", Map.of(), consumer);
        assertEquals(0, getJson("/api/merchant/prep?date=" + today, merchant)
                .path("data").path("subscriptionPortions").asInt());

        postOk("/api/subscriptions/" + id + "/resume", Map.of(), consumer);
        assertEquals(2, getJson("/api/merchant/prep?date=" + today, merchant)
                .path("data").path("subscriptionPortions").asInt());

        postOk("/api/subscriptions/" + id + "/cancel", Map.of(), consumer);
        assertEquals(0, getJson("/api/merchant/prep?date=" + today, merchant)
                .path("data").path("subscriptionPortions").asInt());
    }

    @Test
    void recipeQuantitiesBecomePurchaseLines() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant = login("merchant", "Merchant@123");
        String today = LocalDate.now().toString();

        postOk("/api/subscriptions", Map.of(
                "spuId", 1,
                "pickupSlot", "12:00-12:30",
                "weekdays", ALL_WEEKDAYS,
                "startDate", today,
                "quantity", 2
        ), consumer);

        JsonNode saved = putOk("/api/merchant/products/1/ingredients", Map.of(
                "items", List.of(
                        Map.of("name", "鸡胸肉", "quantityPerPortion", 0.15, "unit", "kg"),
                        Map.of("name", "藜麦", "quantityPerPortion", 0.08, "unit", "kg")
                )
        ), merchant).path("data");
        assertEquals(2, saved.size());

        JsonNode summary = getJson("/api/merchant/prep?date=" + today, merchant).path("data");
        JsonNode item = findItem(summary, 1);
        assertNotNull(item);
        assertEquals(2, item.path("recipeCount").asInt());

        JsonNode chicken = findPurchaseLine(summary, "鸡胸肉", "kg");
        assertNotNull(chicken);
        assertEquals(0, chicken.path("quantity").decimalValue()
                .compareTo(new BigDecimal("0.300")));
        JsonNode quinoa = findPurchaseLine(summary, "藜麦", "kg");
        assertNotNull(quinoa);
        assertEquals(0, quinoa.path("quantity").decimalValue()
                .compareTo(new BigDecimal("0.160")));
        assertEquals(0, summary.path("missingRecipes").size());
    }

    @Test
    void clearingRecipeMarksItemAsMissing() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant = login("merchant", "Merchant@123");
        String today = LocalDate.now().toString();

        postOk("/api/subscriptions", Map.of(
                "spuId", 1,
                "pickupSlot", "12:00-12:30",
                "weekdays", ALL_WEEKDAYS,
                "startDate", today,
                "quantity", 1
        ), consumer);
        putOk("/api/merchant/products/1/ingredients", Map.of("items", List.of()), merchant);

        JsonNode summary = getJson("/api/merchant/prep?date=" + today, merchant).path("data");
        assertEquals(0, summary.path("purchaseLines").size());
        JsonNode missing = summary.path("missingRecipes").get(0);
        assertNotNull(missing);
        assertEquals(1, missing.path("spuId").asLong());
        assertEquals(1, missing.path("totalPortions").asInt());
    }

    @Test
    void prepIsScopedToMerchantShopAndValidatesInput() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant = login("merchant", "Merchant@123");
        MockHttpSession merchant2 = login("merchant2", "Merchant@123");
        String today = LocalDate.now().toString();

        postOk("/api/subscriptions", Map.of(
                "spuId", 9,
                "pickupSlot", "12:00-12:30",
                "weekdays", ALL_WEEKDAYS,
                "startDate", today,
                "quantity", 1
        ), consumer);

        JsonNode shop1Prep = getJson("/api/merchant/prep?date=" + today, merchant).path("data");
        assertEquals(0, shop1Prep.path("subscriptionPortions").asInt());
        JsonNode shop2Prep = getJson("/api/merchant/prep?date=" + today, merchant2).path("data");
        assertEquals(1, shop2Prep.path("subscriptionPortions").asInt());

        MvcResult foreignRecipe = getResult("/api/merchant/products/1/ingredients", merchant2);
        assertEquals(404, foreignRecipe.getResponse().getStatus());
        assertEquals(200, getResult("/api/merchant/products/9/ingredients", merchant2)
                .getResponse().getStatus());

        MvcResult negativeQuantity = putJson("/api/merchant/products/1/ingredients", Map.of(
                "items", List.of(Map.of(
                        "name", "鸡胸肉",
                        "quantityPerPortion", -0.1,
                        "unit", "kg"))
        ), merchant);
        assertEquals(400, negativeQuantity.getResponse().getStatus());

        MvcResult duplicate = putJson("/api/merchant/products/1/ingredients", Map.of(
                "items", List.of(
                        Map.of("name", "鸡胸肉", "quantityPerPortion", 0.1, "unit", "kg"),
                        Map.of("name", "鸡胸肉", "quantityPerPortion", 0.2, "unit", "kg"))
        ), merchant);
        assertEquals(400, duplicate.getResponse().getStatus());

        String tooFar = LocalDate.now().plusDays(8).toString();
        assertEquals(400, getResult("/api/merchant/prep?date=" + tooFar, merchant)
                .getResponse().getStatus());
        assertEquals(401, getResult("/api/merchant/prep?date=" + today, null)
                .getResponse().getStatus());
    }

    @Test
    void merchantCanOverridePurchaseSuggestion() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant = login("merchant", "Merchant@123");
        String today = LocalDate.now().toString();

        postOk("/api/subscriptions", Map.of(
                "spuId", 1,
                "pickupSlot", "12:00-12:30",
                "weekdays", ALL_WEEKDAYS,
                "startDate", today,
                "quantity", 2
        ), consumer);

        JsonNode initial = getJson("/api/merchant/prep?date=" + today, merchant).path("data");
        assertFalse(initial.path("purchaseCustomized").asBoolean());
        assertEquals(initial.path("suggestedPurchaseLines").size(),
                initial.path("purchaseLines").size());
        JsonNode suggestedChicken = findLine(
                initial.path("suggestedPurchaseLines"), "鸡胸肉", "kg");
        assertNotNull(suggestedChicken);
        assertEquals(0, suggestedChicken.path("quantity").decimalValue()
                .compareTo(new BigDecimal("0.300")));

        JsonNode saved = postOk("/api/merchant/prep/purchase", Map.of(
                "date", today,
                "note", "周五加量",
                "items", List.of(
                        Map.of("name", "鸡胸肉", "quantity", 0.5, "unit", "kg"),
                        Map.of("name", "生菜", "quantity", 1, "unit", "kg")
                )
        ), merchant).path("data");

        assertTrue(saved.path("purchaseCustomized").asBoolean());
        assertEquals("周五加量", saved.path("purchaseNote").asText());
        assertEquals(2, saved.path("purchaseLines").size());
        JsonNode chicken = findLine(saved.path("purchaseLines"), "鸡胸肉", "kg");
        assertNotNull(chicken);
        assertEquals(0, chicken.path("quantity").decimalValue()
                .compareTo(new BigDecimal("0.500")));
        assertNotNull(findLine(saved.path("purchaseLines"), "生菜", "kg"));
        assertNull(findLine(saved.path("suggestedPurchaseLines"), "生菜", "kg"));
        assertEquals(5, saved.path("suggestedPurchaseLines").size());

        JsonNode persisted = getJson("/api/merchant/prep?date=" + today, merchant).path("data");
        assertTrue(persisted.path("purchaseCustomized").asBoolean());
        assertEquals(2, persisted.path("purchaseLines").size());
    }

    @Test
    void resetPurchaseRestoresSystemSuggestion() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant = login("merchant", "Merchant@123");
        String today = LocalDate.now().toString();

        postOk("/api/subscriptions", Map.of(
                "spuId", 1,
                "pickupSlot", "12:00-12:30",
                "weekdays", ALL_WEEKDAYS,
                "startDate", today,
                "quantity", 1
        ), consumer);
        postOk("/api/merchant/prep/purchase", Map.of(
                "date", today,
                "items", List.of(Map.of("name", "鸡胸肉", "quantity", 1.2, "unit", "kg"))
        ), merchant);

        JsonNode reset = deleteOk("/api/merchant/prep/purchase?date=" + today, merchant)
                .path("data");
        assertFalse(reset.path("purchaseCustomized").asBoolean());
        assertTrue(reset.path("purchaseNote").isNull());
        assertEquals(reset.path("suggestedPurchaseLines").size(),
                reset.path("purchaseLines").size());
        JsonNode chicken = findLine(reset.path("purchaseLines"), "鸡胸肉", "kg");
        assertNotNull(chicken);
        assertEquals(0, chicken.path("quantity").decimalValue()
                .compareTo(new BigDecimal("0.150")));
    }

    @Test
    void emptyCustomPurchaseIsAllowed() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant = login("merchant", "Merchant@123");
        String today = LocalDate.now().toString();

        postOk("/api/subscriptions", Map.of(
                "spuId", 1,
                "pickupSlot", "12:00-12:30",
                "weekdays", ALL_WEEKDAYS,
                "startDate", today,
                "quantity", 1
        ), consumer);

        JsonNode saved = postOk("/api/merchant/prep/purchase", Map.of(
                "date", today,
                "note", "今天不采购",
                "items", List.of()
        ), merchant).path("data");
        assertTrue(saved.path("purchaseCustomized").asBoolean());
        assertEquals(0, saved.path("purchaseLines").size());
        assertEquals("今天不采购", saved.path("purchaseNote").asText());
        assertTrue(saved.path("suggestedPurchaseLines").size() > 0);
    }

    @Test
    void customPurchaseValidationAndShopIsolation() throws Exception {
        MockHttpSession merchant = login("merchant", "Merchant@123");
        MockHttpSession merchant2 = login("merchant2", "Merchant@123");
        String today = LocalDate.now().toString();

        postOk("/api/merchant/prep/purchase", Map.of(
                "date", today,
                "items", List.of(Map.of("name", "鸡胸肉", "quantity", 0.6, "unit", "kg"))
        ), merchant);
        JsonNode otherShop = getJson("/api/merchant/prep?date=" + today, merchant2).path("data");
        assertFalse(otherShop.path("purchaseCustomized").asBoolean());

        MvcResult duplicate = postJson("/api/merchant/prep/purchase", Map.of(
                "date", today,
                "items", List.of(
                        Map.of("name", "鸡胸肉", "quantity", 0.5, "unit", "kg"),
                        Map.of("name", "鸡胸肉", "quantity", 0.6, "unit", "kg"))
        ), merchant);
        assertEquals(400, duplicate.getResponse().getStatus());

        MvcResult negative = postJson("/api/merchant/prep/purchase", Map.of(
                "date", today,
                "items", List.of(Map.of("name", "鸡胸肉", "quantity", -0.1, "unit", "kg"))
        ), merchant);
        assertEquals(400, negative.getResponse().getStatus());

        String tooFar = LocalDate.now().plusDays(8).toString();
        MvcResult farDate = postJson("/api/merchant/prep/purchase", Map.of(
                "date", tooFar,
                "items", List.of(Map.of("name", "鸡胸肉", "quantity", 0.5, "unit", "kg"))
        ), merchant);
        assertEquals(400, farDate.getResponse().getStatus());
    }

    @Test
    void lockSnapshotFreezesSheetAndTracksLiveChanges() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant = login("merchant", "Merchant@123");
        MockHttpSession merchant2 = login("merchant2", "Merchant@123");
        String today = LocalDate.now().toString();

        postOk("/api/subscriptions", Map.of(
                "spuId", 1,
                "pickupSlot", "12:00-12:30",
                "weekdays", ALL_WEEKDAYS,
                "startDate", today,
                "quantity", 2
        ), consumer);

        JsonNode locked = postOk("/api/merchant/prep/snapshot?date=" + today,
                Map.of(), merchant).path("data");
        JsonNode snapshot = locked.path("lockedSnapshot");
        assertFalse(snapshot.isNull());
        assertEquals(2, snapshot.path("totalPortions").asInt());
        assertEquals(2, snapshot.path("subscriptionPortions").asInt());
        assertEquals(1, snapshot.path("items").size());
        assertEquals("12:00-12:30×2", snapshot.path("items").get(0).path("slotsText").asText());
        assertFalse(snapshot.path("lockedByName").asText().isBlank());
        JsonNode lockedChicken = findLine(snapshot.path("purchaseLines"), "鸡胸肉", "kg");
        assertNotNull(lockedChicken);
        assertEquals(0, lockedChicken.path("quantity").decimalValue()
                .compareTo(new BigDecimal("0.300")));

        postOk("/api/subscriptions", Map.of(
                "spuId", 1,
                "pickupSlot", "12:30-13:00",
                "weekdays", ALL_WEEKDAYS,
                "startDate", today,
                "quantity", 1
        ), consumer);

        JsonNode live = getJson("/api/merchant/prep?date=" + today, merchant).path("data");
        assertEquals(3, live.path("subscriptionPortions").asInt());
        assertEquals(2, live.path("lockedSnapshot").path("subscriptionPortions").asInt());
        assertEquals(2, live.path("lockedSnapshot").path("items").get(0)
                .path("totalPortions").asInt());

        JsonNode relocked = postOk("/api/merchant/prep/snapshot?date=" + today,
                Map.of(), merchant).path("data").path("lockedSnapshot");
        assertEquals(3, relocked.path("totalPortions").asInt());
        JsonNode relockedChicken = findLine(relocked.path("purchaseLines"), "鸡胸肉", "kg");
        assertNotNull(relockedChicken);
        assertEquals(0, relockedChicken.path("quantity").decimalValue()
                .compareTo(new BigDecimal("0.450")));

        assertTrue(getJson("/api/merchant/prep?date=" + today, merchant2)
                .path("data").path("lockedSnapshot").isNull());

        String tooFar = LocalDate.now().plusDays(8).toString();
        assertEquals(400, postJson("/api/merchant/prep/snapshot?date=" + tooFar,
                Map.of(), merchant).getResponse().getStatus());
        assertEquals(401, postJson("/api/merchant/prep/snapshot?date=" + today,
                Map.of(), null).getResponse().getStatus());
    }

    @Test
    void lockSnapshotKeepsMerchantPurchaseVersion() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant = login("merchant", "Merchant@123");
        String today = LocalDate.now().toString();

        postOk("/api/subscriptions", Map.of(
                "spuId", 1,
                "pickupSlot", "12:00-12:30",
                "weekdays", ALL_WEEKDAYS,
                "startDate", today,
                "quantity", 2
        ), consumer);
        postOk("/api/merchant/prep/purchase", Map.of(
                "date", today,
                "note", "周五加量",
                "items", List.of(
                        Map.of("name", "鸡胸肉", "quantity", 0.5, "unit", "kg"),
                        Map.of("name", "生菜", "quantity", 1, "unit", "kg"))
        ), merchant);

        JsonNode locked = postOk("/api/merchant/prep/snapshot?date=" + today,
                Map.of(), merchant).path("data").path("lockedSnapshot");
        assertEquals("周五加量", locked.path("purchaseNote").asText());
        assertEquals(2, locked.path("purchaseLines").size());
        JsonNode lockedChicken = findLine(locked.path("purchaseLines"), "鸡胸肉", "kg");
        assertNotNull(lockedChicken);
        assertEquals(0, lockedChicken.path("quantity").decimalValue()
                .compareTo(new BigDecimal("0.500")));

        deleteOk("/api/merchant/prep/purchase?date=" + today, merchant);
        JsonNode afterReset = getJson("/api/merchant/prep?date=" + today, merchant)
                .path("data");
        assertEquals(5, afterReset.path("purchaseLines").size());
        assertEquals(2, afterReset.path("lockedSnapshot").path("purchaseLines").size());
        assertEquals("周五加量", afterReset.path("lockedSnapshot")
                .path("purchaseNote").asText());

        JsonNode relocked = postOk("/api/merchant/prep/snapshot?date=" + today,
                Map.of(), merchant).path("data").path("lockedSnapshot");
        assertEquals(5, relocked.path("purchaseLines").size());
        assertTrue(relocked.path("purchaseNote").isNull());
    }

    private JsonNode deleteOk(String url, MockHttpSession session) throws Exception {
        MockHttpServletRequestBuilder builder = delete(url);
        if (session != null) {
            builder.session(session);
        }
        MvcResult result = mockMvc.perform(builder).andReturn();
        assertEquals(200, result.getResponse().getStatus(),
                result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        return read(result);
    }

    private JsonNode findLine(JsonNode lines, String name, String unit) {
        for (JsonNode line : lines) {
            if (name.equals(line.path("name").asText()) && unit.equals(line.path("unit").asText())) {
                return line;
            }
        }
        return null;
    }

    private JsonNode findItem(JsonNode summary, long spuId) {
        for (JsonNode item : summary.path("items")) {
            if (item.path("spuId").asLong() == spuId) {
                return item;
            }
        }
        return null;
    }

    private JsonNode findPurchaseLine(JsonNode summary, String name, String unit) {
        for (JsonNode line : summary.path("purchaseLines")) {
            if (name.equals(line.path("name").asText()) && unit.equals(line.path("unit").asText())) {
                return line;
            }
        }
        return null;
    }
}
