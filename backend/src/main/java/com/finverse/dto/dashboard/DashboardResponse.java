package com.finverse.dto.dashboard;

import com.finverse.dto.budget.BudgetResponse;
import java.math.BigDecimal;
import java.util.List;

public record DashboardResponse(
        String periodMonth,
        BigDecimal totalIncome,
        BigDecimal totalExpense,
        BigDecimal balance,
        List<CategoryBreakdownItem> expenseByCategory,
        List<MonthlyComparisonItem> monthlyComparison,
        List<BudgetResponse> budgetAlerts
) {
    public record CategoryBreakdownItem(
            Long categoryId,
            String categoryName,
            String categoryIcon,
            BigDecimal amount,
            double percentage
    ) {}

    public record MonthlyComparisonItem(
            String month,
            BigDecimal income,
            BigDecimal expense
    ) {}
}
