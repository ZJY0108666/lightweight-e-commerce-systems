package com.ec.platform.catalog;

import com.ec.platform.common.ApiResponse;
import com.ec.platform.common.PageResult;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController
@RequestMapping("/api/merchant")
@PreAuthorize("hasRole('MERCHANT')")
public class MerchantCatalogController {

    private final MerchantCatalogService merchantCatalogService;

    public MerchantCatalogController(MerchantCatalogService merchantCatalogService) {
        this.merchantCatalogService = merchantCatalogService;
    }

    @GetMapping("/shop")
    public ApiResponse<MerchantShopDto> shop() {
        return ApiResponse.ok(merchantCatalogService.getShop());
    }

    @PutMapping("/shop")
    public ApiResponse<MerchantShopDto> updateShop(@Valid @RequestBody UpdateShopRequest request) {
        return ApiResponse.ok(merchantCatalogService.updateShop(request));
    }

    @GetMapping("/products")
    public ApiResponse<PageResult<MerchantProductSummaryDto>> products(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.ok(merchantCatalogService.listProducts(status, keyword, page, size));
    }

    @GetMapping("/products/{id}")
    public ApiResponse<MerchantProductDetailDto> product(@PathVariable Long id) {
        return ApiResponse.ok(merchantCatalogService.getProduct(id));
    }

    @PostMapping("/products")
    public ApiResponse<MerchantProductDetailDto> create(@Valid @RequestBody SaveProductRequest request) {
        return ApiResponse.ok(merchantCatalogService.create(request));
    }

    @PutMapping("/products/{id}")
    public ApiResponse<MerchantProductDetailDto> update(@PathVariable Long id,
                                                        @Valid @RequestBody SaveProductRequest request) {
        return ApiResponse.ok(merchantCatalogService.update(id, request));
    }

    @PostMapping("/products/{id}/status")
    public ApiResponse<MerchantProductDetailDto> updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateProductStatusRequest request) {
        return ApiResponse.ok(merchantCatalogService.updateStatus(id, request));
    }

    @PostMapping("/products/image")
    public ApiResponse<Map<String, String>> uploadImage(@RequestParam("file") MultipartFile file) {
        return ApiResponse.ok(merchantCatalogService.uploadImage(file));
    }
}
