package com.finverse.dto.recurring;

import com.finverse.entity.TransactionType;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public record CreateRecurringRuleRequest(
        @NotBlank(message = "Tên khoản định kỳ không được để trống")
        @Size(max = 150)
        String title,

        @NotNull(message = "Số tiền không được để trống")
        @DecimalMin(value = "0.01", message = "Số tiền phải lớn hơn 0")
        BigDecimal amount,

        @NotNull(message = "Loại giao dịch không được để trống")
        TransactionType type,

        @Min(1) @Max(28)
        int dayOfMonth,

        Long categoryId,
        Long walletId
) {}
