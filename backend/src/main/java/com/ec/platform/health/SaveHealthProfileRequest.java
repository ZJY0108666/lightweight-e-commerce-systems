package com.ec.platform.health;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record SaveHealthProfileRequest(
        @NotNull(message = "请填写身高")
        @Min(value = 100, message = "身高需在 100—250 cm 之间")
        @Max(value = 250, message = "身高需在 100—250 cm 之间")
        Integer heightCm,
        @NotNull(message = "请填写体重")
        @DecimalMin(value = "30", message = "体重需在 30—300 kg 之间")
        @DecimalMax(value = "300", message = "体重需在 30—300 kg 之间")
        Double weightKg,
        @NotBlank(message = "请选择健康目标")
        String goal,
        @Size(max = 6, message = "过敏原最多选择 6 项")
        List<@Size(max = 20, message = "过敏原名称过长") String> allergens,
        @Size(max = 5, message = "饮食偏好最多选择 5 项")
        List<@Size(max = 20, message = "饮食偏好名称过长") String> dietTags
) {
}
