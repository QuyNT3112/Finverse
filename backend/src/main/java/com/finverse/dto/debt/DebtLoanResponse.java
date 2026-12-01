package com.finverse.dto.debt;

import com.finverse.entity.DebtLoan.DebtStatus;
import com.finverse.entity.DebtLoan.DebtType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record DebtLoanResponse(
        Long debtId,
        DebtType type,
        String counterpartyName,
        BigDecimal principalAmount,
        BigDecimal remainingAmount,
        BigDecimal paidAmount,
        double progressPercent,
        BigDecimal interestRate,
        LocalDate startDate,
        LocalDate dueDate,
        Long daysUntilDue,
        boolean overdue,
        Integer installmentMonths,
        BigDecimal monthlyPayment,
        DebtStatus status,
        String note,
        Long walletId,
        String walletName,
        LocalDateTime createdAt
) {}
