package com.ec.platform.pickup;

import com.ec.platform.common.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/merchant/pickups")
@PreAuthorize("hasRole('MERCHANT')")
public class MerchantPickupController {

    private final SubscriptionPickupService pickupService;

    public MerchantPickupController(SubscriptionPickupService pickupService) {
        this.pickupService = pickupService;
    }

    @GetMapping
    public ApiResponse<MerchantPickupListDto> list(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ApiResponse.ok(pickupService.merchantList(date));
    }

    @PostMapping("/{id}/check-in")
    public ApiResponse<MerchantPickupDto> checkIn(@PathVariable Long id) {
        return ApiResponse.ok(pickupService.checkInById(id));
    }

    @PostMapping("/check-in")
    public ApiResponse<MerchantPickupDto> checkInByCode(
            @Valid @RequestBody CheckInRequest request) {
        return ApiResponse.ok(pickupService.checkInByCode(request));
    }

    @PutMapping("/slots")
    public ApiResponse<MerchantPickupListDto> updateSlots(
            @Valid @RequestBody UpdatePickupSlotsRequest request,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ApiResponse.ok(pickupService.updateSlots(request, date));
    }
}
