package com.ec.platform.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CrossShopSearchIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void searchAllShopsReturnsProductsAcrossActiveShopsWithFiltersAndAllergens() throws Exception {
        MvcResult allResult = mockMvc.perform(get("/api/products/search")
                        .param("page", "1")
                        .param("size", "50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn();

        JsonNode allItems = objectMapper.readTree(allResult.getResponse().getContentAsString())
                .path("data").path("items");
        assertThat(allItems.size()).isGreaterThanOrEqualTo(2);

        Set<Long> shopIds = new HashSet<>();
        for (JsonNode item : allItems) {
            shopIds.add(item.path("shopId").asLong());
            assertThat(item.has("allergens")).isTrue();
        }
        assertThat(shopIds.size()).isGreaterThanOrEqualTo(2);

        MvcResult filteredResult = mockMvc.perform(get("/api/products/search")
                        .param("maxCalories", "500")
                        .param("minProteinGrams", "20")
                        .param("page", "1")
                        .param("size", "50"))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode filteredItems = objectMapper.readTree(filteredResult.getResponse().getContentAsString())
                .path("data").path("items");
        for (JsonNode item : filteredItems) {
            assertThat(item.path("calories").asInt()).isLessThanOrEqualTo(500);
            assertThat(item.path("proteinGrams").asInt()).isGreaterThanOrEqualTo(20);
        }
    }

    @Test
    void cartItemIncludesCaloriesForMiniCartSummary() throws Exception {
        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "consumer",
                                "password", "Consumer@123"
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);

        MvcResult productsRes = mockMvc.perform(get("/api/shops/1/products").param("size", "1"))
                .andExpect(status().isOk())
                .andReturn();
        long spuId = objectMapper.readTree(productsRes.getResponse().getContentAsString())
                .path("data").path("items").get(0).path("id").asLong();

        MvcResult detailRes = mockMvc.perform(get("/api/shops/1/products/" + spuId))
                .andExpect(status().isOk())
                .andReturn();
        long skuId = objectMapper.readTree(detailRes.getResponse().getContentAsString())
                .path("data").path("skus").get(0).path("id").asLong();

        mockMvc.perform(post("/api/cart")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "skuId", skuId,
                                "quantity", 1
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.calories").isNumber());

        mockMvc.perform(get("/api/cart").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].calories").isNumber());
    }
}
