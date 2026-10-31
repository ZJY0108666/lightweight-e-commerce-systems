package com.ec.platform.customer;

import java.util.List;
import java.util.Map;

public record CustomerSegmentListDto(
        Map<String, Long> counts,
        List<CustomerSegmentDto> customers
) {
}
