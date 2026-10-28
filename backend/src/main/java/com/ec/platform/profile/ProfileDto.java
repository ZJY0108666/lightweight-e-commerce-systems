package com.ec.platform.profile;

public record ProfileDto(
        Long id,
        String username,
        String nickname,
        String phoneMasked,
        String roleLabel,
        Long shopId
) {
}
