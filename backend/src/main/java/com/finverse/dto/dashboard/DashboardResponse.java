package com.finverse.dto.dashboard;

import com.finverse.dto.budget.BudgetResponse;
import com.finverse.dto.wallet.WalletResponse;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record DashboardResponse(
        String periodMonth,
        BigDecimal totalIncome,
        BigDecimal totalExpense,
        BigDecimal balance,
        BigDecimal prevIncome,
        BigDecimal prevExpense,
        double incomeChangePct,
        double expenseChangePct,
        double savingsRate,
        BigDecimal projectedExpense,
        BigDecimal totalNetWorth,
        List<WalletResponse> wallets,
        List<TopExpenseItem> topExpenses,
        List<CategoryBreakdownItem> expenseByCategory,
        List<MonthlyComparisonItem> monthlyComparison,
        List<BudgetResponse> budgetAlerts
) {
    public record TopExpenseItem(
            Long txId,
            LocalDate txDate,
            BigDecimal amount,
            String note,
            String categoryName,
            String categoryIcon
    ) {}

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
