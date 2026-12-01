package com.finverse.dto.shared;

import com.finverse.entity.SharedExpense.SplitMode;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record CreateSharedExpenseRequest(
        Long paidByUserId,

        @NotBlank(message = "Mô tả chi tiêu không được để trống")
        @Size(max = 200)
        String description,

        @NotNull(message = "Số tiền không được để trống")
        @DecimalMin(value = "0.01", message = "Số tiền phải lớn hơn 0")
        BigDecimal totalAmount,

        @NotNull(message = "Chế độ chia không được để trống")
        SplitMode splitMode,

        LocalDate expenseDate,

        List<SplitInput> splits
) {
    public record SplitInput(
            @NotNull Long userId,
            BigDecimal percentage,
            BigDecimal exactAmount
    ) {}
}
