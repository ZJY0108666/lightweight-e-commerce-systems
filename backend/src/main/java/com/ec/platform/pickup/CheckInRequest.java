package com.ec.platform.pickup;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

import java.time.LocalDate;

public record CheckInRequest(
        @NotBlank(message = "请输入取餐码")
        @Pattern(regexp = "\\d{6}", message = "取餐码为 6 位数字")
        String code,

        LocalDate date
) {
}
