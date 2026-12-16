package com.ec.platform.web;

import com.ec.platform.common.ApiResponse;
import org.springframework.context.annotation.Profile;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * M0 的 RBAC 冒烟接口，用来验证三端角色隔离；M1 起由真实业务接口替代。
 */
@RestController
@Profile({"dev", "test"})
@RequestMapping("/api/role")
public class RoleDemoController {

    @GetMapping("/consumer")
    @PreAuthorize("hasRole('CONSUMER')")
    public ApiResponse<Map<String, String>> consumer() {
        return ApiResponse.ok(Map.of("role", "CONSUMER", "message", "消费者端权限正常"));
    }

    @GetMapping("/merchant")
    @PreAuthorize("hasRole('MERCHANT')")
    public ApiResponse<Map<String, String>> merchant() {
        return ApiResponse.ok(Map.of("role", "MERCHANT", "message", "商家端权限正常"));
    }

    @GetMapping("/admin")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<Map<String, String>> admin() {
        return ApiResponse.ok(Map.of("role", "ADMIN", "message", "管理端权限正常"));
    }
}
