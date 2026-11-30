package com.finverse.dto.transaction;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public record SplitTransactionRequest(
        @NotEmpty(message = "Danh sách tách không được trống")
        @Size(min = 2, message = "Cần tách thành ít nhất 2 phần")
        @Valid
        List<SplitPart> parts
) {
    public record SplitPart(
            @NotNull(message = "Số tiền phần tách không được để trống")
            @DecimalMin(value = "0.01", message = "Số tiền phải lớn hơn 0")
            BigDecimal amount,
            Long categoryId,
            @Size(max = 500)
            String note
    ) {}
}
