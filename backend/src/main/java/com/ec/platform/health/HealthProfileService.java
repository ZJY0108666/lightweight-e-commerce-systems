package com.ec.platform.health;

import com.ec.platform.common.BusinessException;
import com.ec.platform.common.SecurityUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

@Service
public class HealthProfileService {

    private static final double MEAL_RATIO = 0.4;

    private final HealthProfileRepository healthProfileRepository;

    public HealthProfileService(HealthProfileRepository healthProfileRepository) {
        this.healthProfileRepository = healthProfileRepository;
    }

    @Transactional(readOnly = true)
    public HealthProfileDto getProfile() {
        return healthProfileRepository.findByUserId(SecurityUtils.currentUserId())
                .map(this::toDto)
                .orElseGet(HealthProfileDto::empty);
    }

    @Transactional
    public HealthProfileDto save(SaveHealthProfileRequest request) {
        Long userId = SecurityUtils.currentUserId();
        HealthGoal goal = parseGoal(request.goal());
        List<String> allergens = normalizeTags(request.allergens(), "过敏原");
        List<String> dietTags = normalizeTags(request.dietTags(), "饮食偏好");

        HealthProfile profile = healthProfileRepository.findByUserId(userId).orElseGet(HealthProfile::new);
        profile.setUserId(userId);
        profile.setHeightCm(request.heightCm());
        profile.setWeightKg(request.weightKg());
        profile.setGoal(goal);
        profile.setAllergens(allergens.isEmpty() ? null : String.join(",", allergens));
        profile.setDietTags(dietTags.isEmpty() ? null : String.join(",", dietTags));
        return toDto(healthProfileRepository.save(profile));
    }

    private HealthProfileDto toDto(HealthProfile profile) {
        double weight = profile.getWeightKg();
        int height = profile.getHeightCm();
        HealthGoal goal = profile.getGoal();

        double bmi = weight / Math.pow(height / 100.0, 2);
        double roundedBmi = BigDecimal.valueOf(bmi).setScale(1, RoundingMode.HALF_UP).doubleValue();
        int dailyCalories = roundToTen(weight * calorieFactor(goal));
        int dailyProtein = (int) Math.round(weight * proteinFactor(goal));
        return new HealthProfileDto(
                true,
                height,
                weight,
                goal.name(),
                goal.getLabel(),
                splitTags(profile.getAllergens()),
                splitTags(profile.getDietTags()),
                roundedBmi,
                bmiLabel(roundedBmi),
                dailyCalories,
                roundToTen(dailyCalories * MEAL_RATIO),
                dailyProtein,
                (int) Math.round(dailyProtein * MEAL_RATIO),
                profile.getUpdatedAt()
        );
    }

    private HealthGoal parseGoal(String raw) {
        try {
            return HealthGoal.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException | NullPointerException ex) {
            throw new BusinessException("健康目标只能是 FAT_LOSS、BALANCED 或 MUSCLE_GAIN");
        }
    }

    private List<String> normalizeTags(List<String> values, String fieldLabel) {
        if (values == null) {
            return List.of();
        }
        LinkedHashSet<String> seen = new LinkedHashSet<>();
        for (String value : values) {
            if (value == null) {
                continue;
            }
            String trimmed = value.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            if (trimmed.length() > 20) {
                throw new BusinessException(fieldLabel + "名称过长");
            }
            if (trimmed.contains(",")) {
                throw new BusinessException(fieldLabel + "名称不能包含逗号");
            }
            seen.add(trimmed);
        }
        return new ArrayList<>(seen);
    }

    private List<String> splitTags(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        return Arrays.stream(value.split(","))
                .map(String::trim)
                .filter(tag -> !tag.isEmpty())
                .toList();
    }

    private double calorieFactor(HealthGoal goal) {
        return switch (goal) {
            case FAT_LOSS -> 25;
            case BALANCED -> 30;
            case MUSCLE_GAIN -> 35;
        };
    }

    private double proteinFactor(HealthGoal goal) {
        return switch (goal) {
            case FAT_LOSS -> 1.6;
            case BALANCED -> 1.2;
            case MUSCLE_GAIN -> 1.8;
        };
    }

    private int roundToTen(double value) {
        return (int) Math.round(value / 10.0) * 10;
    }

    private String bmiLabel(double bmi) {
        if (bmi < 18.5) {
            return "偏瘦";
        }
        if (bmi < 24) {
            return "正常";
        }
        if (bmi < 28) {
            return "超重";
        }
        return "肥胖";
    }
}
