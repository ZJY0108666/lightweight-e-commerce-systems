package com.ec.platform.pickup;

import com.ec.platform.common.ApiResponse;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/pickups")
@PreAuthorize("hasRole('CONSUMER')")
public class ConsumerPickupController {

    private final SubscriptionPickupService pickupService;

    public ConsumerPickupController(SubscriptionPickupService pickupService) {
        this.pickupService = pickupService;
    }

    @GetMapping("/mine")
    public ApiResponse<List<PickupDto>> mine(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ApiResponse.ok(pickupService.myPickups(date));
    }
}
