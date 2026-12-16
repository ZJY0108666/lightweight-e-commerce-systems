package com.ec.platform.m10;

import com.ec.platform.m3.M3TestSupport;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;

class M10NutritionReviewIntegrationTest extends M3TestSupport {

    @Test
    void healthProfileComputesTargetsAndValidates() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        JsonNode empty = getJson("/api/health-profile", consumer).path("data");
        assertFalse(empty.path("configured").asBoolean());

        JsonNode saved = putOk("/api/health-profile", Map.of(
                "heightCm", 175,
                "weightKg", 70.0,
                "goal", "FAT_LOSS",
                "allergens", List.of("乳制品"),
                "dietTags", List.of("HIGH_PROTEIN")
        ), consumer).path("data");
        assertTrue(saved.path("configured").asBoolean());
        assertEquals(22.9, saved.path("bmi").asDouble(), 0.01);
        assertEquals("正常", saved.path("bmiLabel").asText());
        assertEquals(1750, saved.path("dailyCalorieTarget").asInt());
        assertEquals(700, saved.path("mealCalorieTarget").asInt());
        assertEquals(112, saved.path("dailyProteinTargetGrams").asInt());
        assertEquals(45, saved.path("mealProteinTargetGrams").asInt());
        assertEquals("乳制品", saved.path("allergens").get(0).asText());

        JsonNode fetched = getJson("/api/health-profile", consumer).path("data");
        assertEquals(175, fetched.path("heightCm").asInt());
        assertEquals("FAT_LOSS", fetched.path("goal").asText());

        MvcResult tooShort = putJson("/api/health-profile", Map.of(
                "heightCm", 50,
                "weightKg", 70.0,
                "goal", "FAT_LOSS"
        ), consumer);
        assertEquals(400, tooShort.getResponse().getStatus());

        MockHttpSession merchant = login("merchant", "Merchant@123");
        assertEquals(403, getResult("/api/health-profile", merchant).getResponse().getStatus());
    }

    @Test
    void nutritionistRecommendationRespectsAllergens() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        putOk("/api/health-profile", Map.of(
                "heightCm", 175,
                "weightKg", 70.0,
                "goal", "FAT_LOSS",
                "allergens", List.of("蛋"),
                "dietTags", List.of()
        ), consumer);

        JsonNode recommendation = postOk("/api/ai/nutritionist",
                Map.of("shopId", 1, "question", "今天想吃得清淡一点"), consumer).path("data");
        assertTrue(recommendation.path("profileConfigured").asBoolean());
        assertTrue(recommendation.path("menuPublished").asBoolean());
        assertFalse(recommendation.path("aiGenerated").asBoolean());
        assertTrue(recommendation.path("items").size() > 0);
        assertFalse(recommendation.path("summary").asText().isBlank());
        assertFalse(recommendation.path("disclaimer").asText().isBlank());

        int calories = 0;
        int protein = 0;
        for (JsonNode item : recommendation.path("items")) {
            assertNotEquals(1, item.path("spuId").asLong(), "含蛋菜品必须被过敏原过滤");
            calories += item.path("calories").asInt();
            protein += item.path("proteinGrams").asInt();
        }
        assertEquals(calories, recommendation.path("totalCalories").asInt());
        assertEquals(protein, recommendation.path("totalProteinGrams").asInt());

        putOk("/api/health-profile", Map.of(
                "heightCm", 175,
                "weightKg", 70.0,
                "goal", "FAT_LOSS",
                "allergens", List.of("蛋", "甲壳类", "麸质", "乳制品", "坚果", "大豆"),
                "dietTags", List.of()
        ), consumer);
        JsonNode strictSafe = postOk("/api/ai/nutritionist",
                Map.of("shopId", 1), consumer).path("data");
        assertTrue(strictSafe.path("items").size() > 0, "扩充后应存在完全无6类常见过敏原的菜品");
        for (JsonNode item : strictSafe.path("items")) {
            JsonNode detail = getJson("/api/shops/1/products/" + item.path("spuId").asLong(), null)
                    .path("data");
            String allergensText = detail.path("allergens").isNull() ? "" : detail.path("allergens").asText("");
            assertFalse(allergensText.contains("蛋"));
            assertFalse(allergensText.contains("甲壳类"));
            assertFalse(allergensText.contains("麸质"));
            assertFalse(allergensText.contains("乳制品"));
            assertFalse(allergensText.contains("坚果"));
            assertFalse(allergensText.contains("大豆"));
        }

        MvcResult guest = postJson("/api/ai/nutritionist", Map.of("shopId", 1), null);
        assertEquals(401, guest.getResponse().getStatus());
    }

    @Test
    void expandedDefaultCatalogAndDailyMenusAreSeededForBothShops() throws Exception {
        JsonNode shop1Products = getJson("/api/shops/1/products?page=1&size=50", null)
                .path("data").path("items");
        assertEquals(12, shop1Products.size());
        JsonNode shop1Menu = getJson("/api/shops/1/daily-menu", null)
                .path("data").path("items");
        assertEquals(10, shop1Menu.size());

        JsonNode shop2Products = getJson("/api/shops/2/products?page=1&size=50", null)
                .path("data").path("items");
        assertEquals(10, shop2Products.size());
        JsonNode shop2Menu = getJson("/api/shops/2/daily-menu", null)
                .path("data").path("items");
        assertEquals(8, shop2Menu.size());
    }

    @Test
    void nutritionistSupportsRotationViaExcludeSpuIdsAndQuestionIntent() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        putOk("/api/health-profile", Map.of(
                "heightCm", 170,
                "weightKg", 60.0,
                "goal", "BALANCED",
                "allergens", List.of(),
                "dietTags", List.of()
        ), consumer);

        JsonNode first = postOk("/api/ai/nutritionist",
                Map.of("shopId", 1), consumer).path("data");
        List<Long> firstIds = new java.util.ArrayList<>();
        for (JsonNode item : first.path("items")) {
            firstIds.add(item.path("spuId").asLong());
        }
        assertFalse(firstIds.isEmpty());

        JsonNode rotated = postOk("/api/ai/nutritionist",
                Map.of("shopId", 1, "excludeSpuIds", firstIds), consumer).path("data");
        List<Long> rotatedIds = new java.util.ArrayList<>();
        for (JsonNode item : rotated.path("items")) {
            rotatedIds.add(item.path("spuId").asLong());
        }
        assertNotEquals(firstIds, rotatedIds, "传入 excludeSpuIds 后应轮换出不同的推荐菜品");

        JsonNode drinkIntent = postOk("/api/ai/nutritionist",
                Map.of("shopId", 1, "question", "下午想加一杯饮品，不要鸡胸"), consumer).path("data");
        assertTrue(drinkIntent.path("summary").asText().contains("饮品"));
        boolean hasDrinkOrNonChicken = false;
        for (JsonNode item : drinkIntent.path("items")) {
            if (item.path("title").asText().contains("茶") || item.path("title").asText().contains("饮")
                    || !item.path("title").asText().contains("鸡胸")) {
                hasDrinkOrNonChicken = true;
            }
        }
        assertTrue(hasDrinkOrNonChicken);
    }

    @Test
    void reviewPhotosCanBeUploadedAndDisplayed() throws Exception {
        MockHttpSession consumer = login("consumer", "Consumer@123");
        MockHttpSession merchant = login("merchant", "Merchant@123");
        String orderNo = completeOrder(consumer, merchant, addressId(consumer), mainSkuId(), "photo");
        long itemId = firstOrderItemId(consumer, orderNo);

        ByteArrayOutputStream jpegOut = new ByteArrayOutputStream();
        BufferedImage img = new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB);
        assertTrue(ImageIO.write(img, "jpg", jpegOut));

        MvcResult uploaded = mockMvc.perform(multipart("/api/reviews/images")
                        .file(new MockMultipartFile("file", "photo.jpg", "image/jpeg", jpegOut.toByteArray()))
                        .session(consumer))
                .andReturn();
        assertEquals(200, uploaded.getResponse().getStatus(),
                uploaded.getResponse().getContentAsString(StandardCharsets.UTF_8));
        String url = read(uploaded).path("data").path("url").asText();
        assertTrue(url.matches("^/uploads/[0-9a-f]{32}\\.jpg$"), url);

        MvcResult badType = mockMvc.perform(multipart("/api/reviews/images")
                        .file(new MockMultipartFile("file", "note.txt", "text/plain", new byte[]{1}))
                        .session(consumer))
                .andReturn();
        assertEquals(400, badType.getResponse().getStatus());

        MvcResult badUrl = postJson("/api/orders/" + orderNo + "/reviews", Map.of(
                "orderItemId", itemId,
                "rating", 5,
                "content", "晒图评价",
                "images", List.of("https://evil.example/photo.jpg")
        ), consumer);
        assertEquals(400, badUrl.getResponse().getStatus());

        JsonNode review = postOk("/api/orders/" + orderNo + "/reviews", Map.of(
                "orderItemId", itemId,
                "rating", 5,
                "content", "晒图评价，份量很足",
                "images", List.of(url)
        ), consumer).path("data");
        assertEquals(1, review.path("images").size());
        assertEquals(url, review.path("images").get(0).asText());

        JsonNode publicReviews = getJson("/api/products/" + PRODUCT_ID + "/reviews", null).path("data");
        JsonNode publicReview = publicReviews.path("items").get(0);
        assertEquals(url, publicReview.path("images").get(0).asText());

        JsonNode merchantReviews = getJson("/api/merchant/reviews", merchant).path("data");
        assertEquals(url, merchantReviews.path("items").get(0).path("images").get(0).asText());

        String secondOrder = completeOrder(consumer, merchant, addressId(consumer), mainSkuId(), "photo-limit");
        long secondItem = firstOrderItemId(consumer, secondOrder);
        MvcResult tooMany = postJson("/api/orders/" + secondOrder + "/reviews", Map.of(
                "orderItemId", secondItem,
                "rating", 4,
                "content", "图片太多",
                "images", List.of(url, url, url, url)
        ), consumer);
        assertEquals(400, tooMany.getResponse().getStatus());
    }
}
