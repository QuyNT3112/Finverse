package com.finverse.dto.debt;

import java.math.BigDecimal;
import java.util.List;

public record DebtLoanSummaryResponse(
        BigDecimal totalDebtRemaining,
        BigDecimal totalLoanRemaining,
        BigDecimal netDebtPosition,
        long overdueCount,
        long dueSoonCount,
        List<DebtLoanResponse> items
) {}
