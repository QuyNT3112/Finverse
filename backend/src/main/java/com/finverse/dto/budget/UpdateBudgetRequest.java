package com.finverse.dto.budget;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.math.BigDecimal;

public record UpdateBudgetRequest(
        @DecimalMin(value = "0.01", message = "Hạn mức phải lớn hơn 0")
        BigDecimal limitAmount,

        @Min(value = 1, message = "Ngưỡng cảnh báo từ 1% đến 100%")
        @Max(value = 100, message = "Ngưỡng cảnh báo từ 1% đến 100%")
        Integer alertThreshold
) {}
