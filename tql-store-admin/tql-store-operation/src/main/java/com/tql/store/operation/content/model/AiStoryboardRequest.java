package com.tql.store.operation.content.model;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AiStoryboardRequest(
        @NotBlank(message = "视频内容描述不能为空")
        @Size(max = 1000, message = "视频内容描述不能超过1000个字符")
        String description,
        @Min(value = 1, message = "分镜数量不能少于1个")
        @Max(value = 8, message = "分镜数量不能超过8个")
        int count) {
}
