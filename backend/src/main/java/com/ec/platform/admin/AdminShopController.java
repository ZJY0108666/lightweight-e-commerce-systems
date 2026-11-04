package com.ec.platform.admin;

import com.ec.platform.catalog.UpdateShopRequest;
import com.ec.platform.common.ApiResponse;
import com.ec.platform.common.PageResult;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/shops")
@PreAuthorize("hasRole('ADMIN')")
public class AdminShopController {

    private final AdminShopService adminShopService;

    public AdminShopController(AdminShopService adminShopService) {
        this.adminShopService = adminShopService;
    }

    @GetMapping
    public ApiResponse<PageResult<AdminShopDto>> list(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.ok(adminShopService.list(status, keyword, page, size));
    }

    @PostMapping
    public ApiResponse<AdminShopDto> create(@Valid @RequestBody UpdateShopRequest request) {
        return ApiResponse.ok(adminShopService.create(request));
    }

    @PutMapping("/{id}")
    public ApiResponse<AdminShopDto> update(@PathVariable Long id,
                                            @Valid @RequestBody UpdateShopRequest request) {
        return ApiResponse.ok(adminShopService.update(id, request));
    }

    @PostMapping("/{id}/status")
    public ApiResponse<AdminShopDto> updateStatus(@PathVariable Long id,
                                                  @Valid @RequestBody UpdateShopStatusRequest request) {
        return ApiResponse.ok(adminShopService.updateStatus(id, request));
    }
}
