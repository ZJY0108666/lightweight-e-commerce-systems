package com.ec.platform.customer;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record RemindCustomersRequest(
        @NotEmpty(message = "请选择要提醒的顾客")
        @Size(max = 50, message = "一次最多提醒 50 位顾客")
        List<Long> userIds
) {
}
