package com.ec.platform.nutrition;

import com.ec.platform.m3.M3TestSupport;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NutritionPlanIntegrationTest extends M3TestSupport {

    @Test
    void planUsesProfileTargetsAndFiltersAllergens() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        saveProfile(consumer, 170, 65, "FAT_LOSS",
                List.of("乳制品"), List.of("HIGH_PROTEIN"));
        String today = LocalDate.now().toString();

        JsonNode plan = getJson("/api/nutrition-plan?shopId=1&startDate=" + today, consumer)
                .path("data");
        assertEquals(7, plan.path("days").size());
        assertEquals("FAT_LOSS", plan.path("goal").asText());
        assertEquals("减脂", plan.path("goalLabel").asText());
        assertTrue(plan.path("profileConfigured").asBoolean());
        assertEquals(650, plan.path("mealCalorieTarget").asInt());
        assertEquals(42, plan.path("mealProteinTargetGrams").asInt());
        assertEquals(65, plan.path("mealCarbsTargetGrams").asInt());
        assertTrue(plan.path("allergens").toString().contains("乳制品"));

        int selectedDays = 0;
        for (JsonNode day : plan.path("days")) {
            JsonNode selected = day.path("selected");
            if (!selected.isNull()) {
                selectedDays++;
                assertFalse(selected.path("allergens").toString().contains("乳制品"),
                        selected.path("title").asText());
                assertTrue(selected.path("calories").asInt() >= 120);
                assertFalse(selected.path("reason").asText().isBlank());
            }
            for (JsonNode alternative : day.path("alternatives")) {
                assertFalse(alternative.path("allergens").toString().contains("乳制品"));
            }
        }
        assertTrue(selectedDays >= 6);
    }

    @Test
    void sugarControlGoalUsesCarbTarget() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        saveProfile(consumer, 170, 65, "SUGAR_CONTROL", List.of(), List.of());
        String today = LocalDate.now().toString();

        JsonNode plan = getJson("/api/nutrition-plan?shopId=1&startDate=" + today, consumer)
                .path("data");
        assertEquals("SUGAR_CONTROL", plan.path("goal").asText());
        assertEquals("控糖", plan.path("goalLabel").asText());
        assertEquals(700, plan.path("mealCalorieTarget").asInt());
        assertEquals(61, plan.path("mealCarbsTargetGrams").asInt());
        JsonNode firstSelected = plan.path("days").get(0).path("selected");
        assertFalse(firstSelected.isNull());
        assertTrue(firstSelected.path("reason").asText().contains("碳水"));
    }

    @Test
    void planSubscribeCreatesGroupedSubscriptionsAndFeedsPrep() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant = login("merchant", "Merchant@123");
        saveProfile(consumer, 170, 65, "MUSCLE_GAIN", List.of(), List.of());
        String today = LocalDate.now().toString();

        JsonNode plan = getJson("/api/nutrition-plan?shopId=1&startDate=" + today, consumer)
                .path("data");
        List<Map<String, Object>> selections = new ArrayList<>();
        Map<Long, Integer> daysBySpu = new LinkedHashMap<>();
        for (JsonNode day : plan.path("days")) {
            if (selections.size() >= 2) {
                break;
            }
            JsonNode selected = day.path("selected");
            if (selected.isNull()) {
                continue;
            }
            selections.add(Map.of(
                    "date", day.path("date").asText(),
                    "spuId", selected.path("spuId").asLong()));
            daysBySpu.merge(selected.path("spuId").asLong(), 1, Integer::sum);
        }
        assertEquals(2, selections.size());

        JsonNode created = postOk("/api/nutrition-plan/subscribe", Map.of(
                "shopId", 1,
                "pickupSlot", "12:00-12:30",
                "quantity", 1,
                "days", selections
        ), consumer).path("data");
        assertEquals(daysBySpu.size(), created.path("subscriptions").size());
        assertEquals(2, created.path("totalPortions").asInt());
        for (JsonNode subscription : created.path("subscriptions")) {
            long spuId = subscription.path("spuId").asLong();
            assertEquals(daysBySpu.get(spuId), subscription.path("weekdays").size());
            assertEquals(1, subscription.path("quantity").asInt());
        }

        JsonNode merchantSubs = getJson("/api/merchant/subscriptions?date=" + today, merchant)
                .path("data");
        assertTrue(merchantSubs.path("totalPortions").asInt() >= 1);
        JsonNode prep = getJson("/api/merchant/prep?date=" + today, merchant).path("data");
        assertTrue(prep.path("subscriptionPortions").asInt() >= 1);
    }

    @Test
    void planSubscribeRejectsAllergenForeignShopAndDuplicateWeekday() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        saveProfile(consumer, 170, 65, "BALANCED", List.of("乳制品"), List.of());
        String today = LocalDate.now().toString();

        assertEquals(400, postJson("/api/nutrition-plan/subscribe", Map.of(
                "shopId", 1,
                "pickupSlot", "12:00-12:30",
                "quantity", 1,
                "days", List.of(Map.of("date", today, "spuId", 6))
        ), consumer).getResponse().getStatus());

        assertEquals(400, postJson("/api/nutrition-plan/subscribe", Map.of(
                "shopId", 1,
                "pickupSlot", "12:00-12:30",
                "quantity", 1,
                "days", List.of(Map.of("date", today, "spuId", 9))
        ), consumer).getResponse().getStatus());

        String sameWeekday = LocalDate.now().plusDays(7).toString();
        assertEquals(400, postJson("/api/nutrition-plan/subscribe", Map.of(
                "shopId", 1,
                "pickupSlot", "12:00-12:30",
                "quantity", 1,
                "days", List.of(
                        Map.of("date", today, "spuId", 1),
                        Map.of("date", sameWeekday, "spuId", 2))
        ), consumer).getResponse().getStatus());
    }

    @Test
    void planWithoutProfileUsesDefaults() throws Exception {
        Registered registered = register("plan" + (System.nanoTime() % 1_000_000L));
        String today = LocalDate.now().toString();
        JsonNode plan = getJson("/api/nutrition-plan?shopId=1&startDate=" + today,
                registered.session()).path("data");
        assertFalse(plan.path("profileConfigured").asBoolean());
        assertEquals("BALANCED", plan.path("goal").asText());
        assertEquals(600, plan.path("mealCalorieTarget").asInt());
        assertEquals(25, plan.path("mealProteinTargetGrams").asInt());
        assertEquals(7, plan.path("days").size());
    }

    private void saveProfile(MockHttpSession session, int height, double weight, String goal,
                             List<String> allergens, List<String> dietTags) throws Exception {
        putOk("/api/health-profile", Map.of(
                "heightCm", height,
                "weightKg", weight,
                "goal", goal,
                "allergens", allergens,
                "dietTags", dietTags
        ), session);
    }
}
