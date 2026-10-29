package com.ec.platform.admin;

import com.ec.platform.common.ApiResponse;
import com.ec.platform.common.PageResult;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminCatalogController {

    private final AdminCatalogService adminCatalogService;

    public AdminCatalogController(AdminCatalogService adminCatalogService) {
        this.adminCatalogService = adminCatalogService;
    }

    @GetMapping("/categories")
    public ApiResponse<List<AdminCategoryDto>> categories() {
        return ApiResponse.ok(adminCatalogService.listCategories());
    }

    @PostMapping("/categories")
    public ApiResponse<AdminCategoryDto> createCategory(
            @Valid @RequestBody SaveCategoryRequest request) {
        return ApiResponse.ok(adminCatalogService.createCategory(request));
    }

    @PutMapping("/categories/{id}")
    public ApiResponse<AdminCategoryDto> updateCategory(
            @PathVariable Long id, @Valid @RequestBody SaveCategoryRequest request) {
        return ApiResponse.ok(adminCatalogService.updateCategory(id, request));
    }

    @GetMapping("/products")
    public ApiResponse<PageResult<AdminProductDto>> products(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.ok(adminCatalogService.listProducts(status, keyword, page, size));
    }

    @PostMapping("/products/{id}/force-off")
    public ApiResponse<AdminProductDto> forceOff(
            @PathVariable Long id, @Valid @RequestBody ForceOffProductRequest request) {
        return ApiResponse.ok(adminCatalogService.forceOff(id, request));
    }

    @PostMapping("/products/{id}/restore")
    public ApiResponse<AdminProductDto> restore(
            @PathVariable Long id, @Valid @RequestBody ForceOffProductRequest request) {
        return ApiResponse.ok(adminCatalogService.restore(id, request));
    }
}
