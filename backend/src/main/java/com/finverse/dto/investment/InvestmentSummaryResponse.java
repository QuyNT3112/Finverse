package com.finverse.dto.investment;

import java.math.BigDecimal;
import java.util.List;

public record InvestmentSummaryResponse(
        BigDecimal liquidCashNetWorth,
        BigDecimal totalCostBasis,
        BigDecimal totalInvestmentValue,
        BigDecimal totalUnrealizedPnl,
        double totalPnlPercent,
        BigDecimal totalDebtRemaining,
        BigDecimal totalLoanRemaining,
        BigDecimal overallNetWorth,
        List<InvestmentResponse> assets
) {}
