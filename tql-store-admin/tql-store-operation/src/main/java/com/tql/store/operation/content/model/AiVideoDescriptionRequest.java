package com.tql.store.operation.content.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AiVideoDescriptionRequest(
        @NotBlank(message = "自然语言描述不能为空")
        @Size(max = 2000, message = "自然语言描述不能超过2000个字符")
        String prompt) {
}
