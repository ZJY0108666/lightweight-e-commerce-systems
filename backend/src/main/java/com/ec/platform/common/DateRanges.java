package com.ec.platform.common;

import java.time.LocalDate;
import java.time.LocalDateTime;

public final class DateRanges {

    private DateRanges() {
    }

    public static LocalDateTime startOfDay(LocalDate date) {
        return date == null ? null : date.atStartOfDay();
    }

    public static LocalDateTime startOfNextDay(LocalDate date) {
        return date == null ? null : date.plusDays(1).atStartOfDay();
    }

    public static void validate(LocalDate from, LocalDate to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new BusinessException("日期范围不正确");
        }
    }
}
