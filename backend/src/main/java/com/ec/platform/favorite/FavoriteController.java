package com.ec.platform.favorite;

import com.ec.platform.catalog.ProductSummaryDto;
import com.ec.platform.common.ApiResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/favorites")
@PreAuthorize("hasRole('CONSUMER')")
public class FavoriteController {

    private final FavoriteService favoriteService;

    public FavoriteController(FavoriteService favoriteService) {
        this.favoriteService = favoriteService;
    }

    @GetMapping
    public ApiResponse<List<ProductSummaryDto>> list() {
        return ApiResponse.ok(favoriteService.list());
    }

    @PostMapping("/{spuId}")
    public ApiResponse<ProductSummaryDto> add(@PathVariable Long spuId) {
        return ApiResponse.ok(favoriteService.add(spuId));
    }

    @DeleteMapping("/{spuId}")
    public ApiResponse<Void> remove(@PathVariable Long spuId) {
        favoriteService.remove(spuId);
        return ApiResponse.ok();
    }
}
