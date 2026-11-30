package com.finverse.dto.budget;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public record CreateBudgetRequest(
        @NotNull(message = "Danh mục không được để trống")
        Long categoryId,

        @NotBlank(message = "Tháng áp dụng không được để trống")
        @Pattern(regexp = "\\d{4}-\\d{2}", message = "Định dạng tháng phải là YYYY-MM")
        String periodMonth,

        @NotNull(message = "Hạn mức không được để trống")
        @DecimalMin(value = "0.01", message = "Hạn mức phải lớn hơn 0")
        BigDecimal limitAmount,

        @Min(value = 1, message = "Ngưỡng cảnh báo từ 1% đến 100%")
        @Max(value = 100, message = "Ngưỡng cảnh báo từ 1% đến 100%")
        Integer alertThreshold
) {}
