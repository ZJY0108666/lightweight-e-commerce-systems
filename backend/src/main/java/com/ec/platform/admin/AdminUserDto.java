package com.ec.platform.admin;

import com.ec.platform.user.User;

import java.time.LocalDateTime;

public record AdminUserDto(
        Long id,
        String username,
        String nickname,
        String phoneMasked,
        String role,
        String roleLabel,
        String status,
        String statusLabel,
        String statusReason,
        Long shopId,
        LocalDateTime createdAt,
        LocalDateTime statusChangedAt
) {
    public static AdminUserDto from(User user) {
        return new AdminUserDto(
                user.getId(),
                user.getUsername(),
                user.getNickname(),
                maskPhone(user.getPhone()),
                user.getRole().name(),
                user.getRole().getLabel(),
                user.getStatus().name(),
                user.getStatus().getLabel(),
                user.getStatusReason(),
                user.getShopId(),
                user.getCreatedAt(),
                user.getStatusChangedAt()
        );
    }

    private static String maskPhone(String phone) {
        if (phone == null || phone.isBlank()) {
            return "未绑定";
        }
        String trimmed = phone.trim();
        if (trimmed.length() < 7) {
            return "***";
        }
        return trimmed.substring(0, 3) + "****" + trimmed.substring(trimmed.length() - 4);
    }
}
