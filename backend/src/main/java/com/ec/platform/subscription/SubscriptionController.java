package com.ec.platform.subscription;

import com.ec.platform.common.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/subscriptions")
@PreAuthorize("hasRole('CONSUMER')")
public class SubscriptionController {

    private final MealSubscriptionService subscriptionService;

    public SubscriptionController(MealSubscriptionService subscriptionService) {
        this.subscriptionService = subscriptionService;
    }

    @GetMapping("/mine")
    public ApiResponse<List<SubscriptionDto>> mine() {
        return ApiResponse.ok(subscriptionService.mine());
    }

    @PostMapping
    public ApiResponse<SubscriptionDto> create(@Valid @RequestBody CreateSubscriptionRequest request) {
        return ApiResponse.ok(subscriptionService.create(request));
    }

    @PostMapping("/{id}/pause")
    public ApiResponse<SubscriptionDto> pause(@PathVariable Long id) {
        return ApiResponse.ok(subscriptionService.pause(id));
    }

    @PostMapping("/{id}/resume")
    public ApiResponse<SubscriptionDto> resume(@PathVariable Long id) {
        return ApiResponse.ok(subscriptionService.resume(id));
    }

    @PostMapping("/{id}/cancel")
    public ApiResponse<SubscriptionDto> cancel(@PathVariable Long id) {
        return ApiResponse.ok(subscriptionService.cancel(id));
    }
}
