package com.ec.platform.auth;

import com.ec.platform.user.Role;

public record AuthUserDto(
        Long id,
        String username,
        String nickname,
        Role role,
        String roleLabel,
        Long shopId
) {

    public static AuthUserDto from(EcUserPrincipal principal) {
        return new AuthUserDto(
                principal.getId(),
                principal.getUsername(),
                principal.getNickname(),
                principal.getRole(),
                principal.getRole().getLabel(),
                principal.getShopId()
        );
    }
}
