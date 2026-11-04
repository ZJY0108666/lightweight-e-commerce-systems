package com.ec.platform.menu;

import com.ec.platform.common.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/api")
public class DailyMenuController {

    private final DailyMenuService dailyMenuService;

    public DailyMenuController(DailyMenuService dailyMenuService) {
        this.dailyMenuService = dailyMenuService;
    }

    @GetMapping("/daily-menu")
    public ApiResponse<DailyMenuDto> publicMenu(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ApiResponse.ok(dailyMenuService.publicMenu(date));
    }

    @GetMapping("/shops/{shopId}/daily-menu")
    public ApiResponse<DailyMenuDto> publicMenuByShop(
            @PathVariable Long shopId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ApiResponse.ok(dailyMenuService.publicMenu(shopId, date));
    }

    @GetMapping("/merchant/daily-menu")
    @PreAuthorize("hasRole('MERCHANT')")
    public ApiResponse<MerchantDailyMenuDto> merchantMenu(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ApiResponse.ok(dailyMenuService.merchantMenu(date));
    }

    @PutMapping("/merchant/daily-menu")
    @PreAuthorize("hasRole('MERCHANT')")
    public ApiResponse<MerchantDailyMenuDto> save(@Valid @RequestBody SaveDailyMenuRequest request) {
        return ApiResponse.ok(dailyMenuService.save(request));
    }
}
