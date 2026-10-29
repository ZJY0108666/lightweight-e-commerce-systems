package com.ec.platform.review;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ReplyReviewRequest(
        @NotBlank(message = "回复内容不能为空")
        @Size(max = 500, message = "回复内容最多 500 字") String content
) {
}
