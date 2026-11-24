package com.ec.platform.pickup;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record UpdatePickupSlotsRequest(
        @NotNull(message = "时段列表不能为空")
        @Size(min = 1, max = 10, message = "时段数量不正确")
        @Valid
        List<SlotItem> slots
) {

    public record SlotItem(
            @NotBlank(message = "时段不能为空")
            @Size(max = 30, message = "时段名称过长")
            String slot,

            @Min(value = 1, message = "容量至少为 1")
            @Max(value = 500, message = "容量最多 500")
            int capacity
    ) {
    }
}
