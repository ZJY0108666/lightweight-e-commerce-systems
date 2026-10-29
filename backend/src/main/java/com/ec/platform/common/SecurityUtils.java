package com.ec.platform.common;

import com.ec.platform.auth.EcUserPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

public final class SecurityUtils {

    private SecurityUtils() {
    }

    public static EcUserPrincipal currentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof EcUserPrincipal principal)) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "未登录或会话已失效");
        }
        return principal;
    }

    public static EcUserPrincipal currentUserOrNull() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof EcUserPrincipal principal)) {
            return null;
        }
        return principal;
    }

    public static Long currentUserId() {
        return currentUser().getId();
    }

    public static Long currentShopId() {
        return currentUser().getShopId();
    }

    public static String currentNicknameOrSystem() {
        EcUserPrincipal principal = currentUserOrNull();
        return principal == null || principal.getNickname() == null ? "系统" : principal.getNickname();
    }
}
