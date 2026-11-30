package com.finverse.dto.goal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record DepositGoalRequest(
        @NotNull(message = "Số tiền nạp thêm không được để trống")
        @DecimalMin(value = "0.01", message = "Số tiền nạp thêm phải lớn hơn 0")
        BigDecimal amount
) {}
