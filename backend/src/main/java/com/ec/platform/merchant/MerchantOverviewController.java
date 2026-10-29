package com.ec.platform.merchant;

import com.ec.platform.common.ApiResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/merchant/overview")
@PreAuthorize("hasRole('MERCHANT')")
public class MerchantOverviewController {

    private final MerchantOverviewService merchantOverviewService;

    public MerchantOverviewController(MerchantOverviewService merchantOverviewService) {
        this.merchantOverviewService = merchantOverviewService;
    }

    @GetMapping
    public ApiResponse<MerchantOverviewDto> overview() {
        return ApiResponse.ok(merchantOverviewService.overview());
    }
}
