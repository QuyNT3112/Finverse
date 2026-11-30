package com.finverse.dto.goal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public record UpdateSavingGoalRequest(
        @Size(max = 150, message = "Tên mục tiêu tối đa 150 ký tự")
        String goalName,

        @DecimalMin(value = "1", message = "Số tiền mục tiêu phải lớn hơn 0")
        BigDecimal targetAmount,

        @DecimalMin(value = "0", message = "Số tiền đã tích lũy không được âm")
        BigDecimal currentAmount,

        LocalDate deadline
) {}
