package com.ec.platform.menu;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record DailyMenuDto(
        LocalDate date,
        LocalDateTime cutoffAt,
        String pickupNote,
        boolean published,
        boolean cutoffPassed,
        List<DailyMenuItemDto> items
) {
}
