package com.ec.platform.review;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SubmitReviewRequest(
        @NotNull(message = "订单明细不能为空") Long orderItemId,
        @Min(value = 1, message = "评分最低 1 星")
        @Max(value = 5, message = "评分最高 5 星") int rating,
        @NotBlank(message = "评价内容不能为空")
        @Size(max = 500, message = "评价内容最多 500 字") String content
) {
}
