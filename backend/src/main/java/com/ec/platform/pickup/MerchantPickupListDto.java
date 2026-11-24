package com.ec.platform.pickup;

import java.time.LocalDate;
import java.util.List;

public record MerchantPickupListDto(
        LocalDate date,
        List<PickupSlotDto> slots,
        List<MerchantPickupDto> pickups,
        int totalPickups,
        int pendingPickups,
        int pickedPickups,
        int totalPortions,
        int pickedPortions
) {
}
