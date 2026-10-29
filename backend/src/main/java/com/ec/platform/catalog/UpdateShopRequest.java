package com.ec.platform.catalog;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateShopRequest(
        @NotBlank(message = "店铺名称不能为空")
        @Size(max = 80, message = "店铺名称最多 80 字") String name,
        @Size(max = 300, message = "店铺简介最多 300 字") String intro,
        @Size(max = 100, message = "联系方式最多 100 字") String contact,
        @Size(max = 300, message = "退货地址最多 300 字") String returnAddress
) {
}
