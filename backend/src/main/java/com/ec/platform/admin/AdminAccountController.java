package com.ec.platform.admin;

import com.ec.platform.common.ApiResponse;
import com.ec.platform.common.PageResult;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/accounts")
@PreAuthorize("hasRole('ADMIN')")
public class AdminAccountController {

    private final AdminAccountService adminAccountService;

    public AdminAccountController(AdminAccountService adminAccountService) {
        this.adminAccountService = adminAccountService;
    }

    @GetMapping
    public ApiResponse<PageResult<AdminUserDto>> list(
            @RequestParam String role,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.ok(adminAccountService.list(role, keyword, status, page, size));
    }

    @PostMapping("/{id}/status")
    public ApiResponse<AdminUserDto> updateStatus(@PathVariable Long id,
                                                  @Valid @RequestBody UpdateUserStatusRequest request) {
        return ApiResponse.ok(adminAccountService.updateStatus(id, request));
    }

    @PostMapping("/{id}/reset-password")
    public ApiResponse<AdminUserDto> resetPassword(@PathVariable Long id,
                                                   @Valid @RequestBody ResetPasswordRequest request) {
        return ApiResponse.ok(adminAccountService.resetPassword(id, request));
    }

    @PostMapping("/merchants")
    public ApiResponse<AdminUserDto> createMerchant(
            @Valid @RequestBody CreateMerchantRequest request) {
        return ApiResponse.ok(adminAccountService.createMerchant(request));
    }
}
