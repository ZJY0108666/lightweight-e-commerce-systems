package com.ec.platform.ai;

import jakarta.validation.constraints.NotNull;

public record ReviewReplyRequest(
        @NotNull(message = "评价不能为空") Long reviewId
) {
}
