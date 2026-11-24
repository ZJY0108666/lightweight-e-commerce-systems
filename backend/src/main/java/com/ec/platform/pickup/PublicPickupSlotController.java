package com.ec.platform.pickup;

import com.ec.platform.common.ApiResponse;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/shops")
public class PublicPickupSlotController {

    private final PickupSlotService pickupSlotService;

    public PublicPickupSlotController(PickupSlotService pickupSlotService) {
        this.pickupSlotService = pickupSlotService;
    }

    @GetMapping("/{shopId}/pickup-slots")
    public ApiResponse<List<PickupSlotDto>> slots(
            @PathVariable Long shopId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        LocalDate target = date == null ? LocalDate.now() : date;
        return ApiResponse.ok(pickupSlotService.slotsForDate(shopId, target));
    }
}
