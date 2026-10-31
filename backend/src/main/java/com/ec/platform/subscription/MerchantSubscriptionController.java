package com.ec.platform.subscription;

import com.ec.platform.common.ApiResponse;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/merchant/subscriptions")
@PreAuthorize("hasRole('MERCHANT')")
public class MerchantSubscriptionController {

    private final MealSubscriptionService subscriptionService;

    public MerchantSubscriptionController(MealSubscriptionService subscriptionService) {
        this.subscriptionService = subscriptionService;
    }

    @GetMapping
    public ApiResponse<MerchantSubscriptionListDto> list(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ApiResponse.ok(subscriptionService.merchantList(date));
    }
}
