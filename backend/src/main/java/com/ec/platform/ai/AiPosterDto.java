package com.ec.platform.ai;

import java.time.LocalDate;
import java.util.List;

public record AiPosterDto(
        LocalDate date,
        String title,
        List<String> lines,
        String copyText,
        boolean aiPolished
) {
}
