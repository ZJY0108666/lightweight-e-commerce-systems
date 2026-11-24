package com.ec.platform.order;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CreateOrderRequest(
        @NotNull(message = "请选择收货地址") Long addressId,

        String fulfillmentType,

        String pickupSlot,

        @NotEmpty(message = "请选择要购买的商品")
        @Size(max = 20, message = "单笔订单最多 20 个商品规格")
        @Valid
        List<@NotNull(message = "商品项不能为空") OrderItemRequest> items,

        @NotBlank(message = "缺少请求标识，请刷新后重试")
        @Size(max = 64, message = "请求标识过长")
        String clientRequestId
) {
}
