package com.ec.platform.nutrition;

import com.ec.platform.catalog.Spu;

import java.util.Arrays;
import java.util.List;

/**
 * 营养推荐共用规则：过敏原硬过滤 + 饮食偏好硬过滤。
 * AI 营养师和一周营养计划共用，避免两处口径漂移。
 */
public final class NutritionRules {

    private NutritionRules() {
    }

    public static boolean allowed(Spu spu, List<String> allergens, List<String> dietTags) {
        List<String> spuAllergens = splitCsv(spu.getAllergens());
        for (String allergen : allergens == null ? List.<String>of() : allergens) {
            if (spuAllergens.contains(allergen)) {
                return false;
            }
        }
        List<String> spuDietTags = splitCsv(spu.getDietTags());
        List<String> preferences = dietTags == null ? List.of() : dietTags;
        if (preferences.contains("VEGETARIAN") && !spuDietTags.contains("VEGETARIAN")) {
            return false;
        }
        if (preferences.contains("GLUTEN_FREE") && spuAllergens.contains("麸质")) {
            return false;
        }
        if (preferences.contains("DAIRY_FREE") && spuAllergens.contains("乳制品")) {
            return false;
        }
        return true;
    }

    public static List<String> splitCsv(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        return Arrays.stream(value.split(","))
                .map(String::trim)
                .filter(tag -> !tag.isEmpty())
                .toList();
    }
}
