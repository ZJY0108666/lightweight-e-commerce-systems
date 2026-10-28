package com.ec.platform.address;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AddressRequest(
        @NotBlank(message = "收货人不能为空")
        @Size(max = 30, message = "收货人最多 30 个字符")
        String receiver,

        @NotBlank(message = "手机号不能为空")
        @Pattern(regexp = "^[0-9+\\- ]{6,20}$", message = "手机号格式不正确")
        String phone,

        @NotBlank(message = "收货地址不能为空")
        @Size(max = 300, message = "收货地址最多 300 个字符")
        String addressLine,

        boolean isDefault
) {
}
