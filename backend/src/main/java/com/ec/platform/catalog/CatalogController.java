package com.ec.platform.catalog;

import com.ec.platform.common.ApiResponse;
import com.ec.platform.common.PageResult;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class CatalogController {

    private final CatalogService catalogService;

    public CatalogController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping("/categories")
    public ApiResponse<List<CategoryDto>> categories() {
        return ApiResponse.ok(catalogService.listCategories());
    }

    @GetMapping("/shop")
    public ApiResponse<ShopDto> shop() {
        return ApiResponse.ok(catalogService.getShop());
    }

    @GetMapping("/products")
    public ApiResponse<PageResult<ProductSummaryDto>> products(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(defaultValue = "newest") String sort,
            @RequestParam(required = false) Long minPriceCents,
            @RequestParam(required = false) Long maxPriceCents,
            @RequestParam(required = false) Boolean inStock,
            @RequestParam(required = false) String goal,
            @RequestParam(required = false) String dietTag,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "12") int size) {
        return ApiResponse.ok(catalogService.listProducts(
                keyword, categoryId, sort, minPriceCents, maxPriceCents, inStock, goal, dietTag, page, size));
    }

    @GetMapping("/products/{id}")
    public ApiResponse<ProductDetailDto> product(@PathVariable Long id) {
        return ApiResponse.ok(catalogService.getProduct(id));
    }
}
