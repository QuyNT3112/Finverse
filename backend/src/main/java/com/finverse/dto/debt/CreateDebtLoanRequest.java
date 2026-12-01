package com.finverse.dto.debt;

import com.finverse.entity.DebtLoan.DebtType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateDebtLoanRequest(
        @NotNull(message = "Loại khoản nợ/cho vay không được để trống")
        DebtType type,

        @NotBlank(message = "Tên đối tác không được để trống")
        @Size(max = 120)
        String counterpartyName,

        @NotNull(message = "Số tiền gốc không được để trống")
        @DecimalMin(value = "0.01", message = "Số tiền phải lớn hơn 0")
        BigDecimal principalAmount,

        BigDecimal interestRate,
        LocalDate startDate,
        LocalDate dueDate,
        Integer installmentMonths,
        Long walletId,
        @Size(max = 500)
        String note
) {}
