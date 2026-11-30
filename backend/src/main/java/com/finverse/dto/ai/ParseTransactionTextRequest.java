package com.finverse.dto.ai;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ParseTransactionTextRequest(
        @NotBlank(message = "Nội dung không được để trống")
        @Size(max = 1000)
        String text
) {}
