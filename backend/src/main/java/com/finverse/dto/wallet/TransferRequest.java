package com.finverse.dto.wallet;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record TransferRequest(
        @NotNull(message = "Vui lòng chọn ví nguồn")
        Long fromWalletId,

        @NotNull(message = "Vui lòng chọn ví đích")
        Long toWalletId,

        @NotNull(message = "Số tiền chuyển không được để trống")
        @DecimalMin(value = "0.01", message = "Số tiền phải lớn hơn 0")
        BigDecimal amount,

        LocalDate txDate,

        @Size(max = 500)
        String note
) {}
