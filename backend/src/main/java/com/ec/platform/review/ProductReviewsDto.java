package com.ec.platform.review;

import java.util.List;

public record ProductReviewsDto(
        double averageRating,
        long total,
        int page,
        int size,
        List<ReviewDto> items
) {
}
