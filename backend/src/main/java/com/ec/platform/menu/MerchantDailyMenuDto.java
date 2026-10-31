package com.ec.platform.menu;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record MerchantDailyMenuDto(
        LocalDate date,
        LocalDateTime cutoffAt,
        String pickupNote,
        boolean published,
        List<MerchantDailyMenuItemDto> items,
        List<DailyMenuCandidateDto> candidates
) {
}
