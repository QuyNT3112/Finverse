package com.finverse.dto.ai;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AiChatRequest(
        @NotBlank(message = "Câu hỏi không được để trống")
        @Size(max = 1000, message = "Câu hỏi tối đa 1000 ký tự")
        String question,

        @Pattern(regexp = "^(\\d{4}-\\d{2})?$", message = "Kỳ dữ liệu phải có định dạng YYYY-MM")
        String periodMonth
) {}
