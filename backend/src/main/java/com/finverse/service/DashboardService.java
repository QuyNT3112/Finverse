package com.finverse.service;

import com.finverse.dto.budget.BudgetResponse;
import com.finverse.dto.dashboard.DashboardResponse;
import com.finverse.dto.dashboard.DashboardResponse.CategoryBreakdownItem;
import com.finverse.dto.dashboard.DashboardResponse.MonthlyComparisonItem;
import com.finverse.entity.TransactionType;
import com.finverse.exception.BadRequestException;
import com.finverse.repository.TransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
public class DashboardService {

    private final TransactionRepository txRepo;
    private final BudgetService budgetService;

    public DashboardService(TransactionRepository txRepo, BudgetService budgetService) {
        this.txRepo = txRepo;
        this.budgetService = budgetService;
    }

    @Transactional(readOnly = true)
    public DashboardResponse getSummary(Long userId, String periodMonth) {
        YearMonth ym = parseYearMonth(periodMonth);
        LocalDate from = ym.atDay(1);
        LocalDate to = ym.atEndOfMonth();

        BigDecimal totalIncome = nvl(txRepo.sumByUserAndTypeAndPeriod(userId, TransactionType.INCOME, from, to));
        BigDecimal totalExpense = nvl(txRepo.sumByUserAndTypeAndPeriod(userId, TransactionType.EXPENSE, from, to));
        BigDecimal balance = totalIncome.subtract(totalExpense);

        // Expense breakdown by category (CONFIRMED only)
        List<Object[]> rows = txRepo.sumConfirmedExpenseByCategoryAndPeriod(userId, from, to);
        List<CategoryBreakdownItem> expenseByCategory = new ArrayList<>(rows.size());
        for (Object[] row : rows) {
            Long categoryId = row[0] != null ? ((Number) row[0]).longValue() : null;
            String categoryName = (String) row[1];
            String categoryIcon = (String) row[2];
            BigDecimal amount = row[3] != null ? new BigDecimal(row[3].toString()) : BigDecimal.ZERO;
            double pct = 0.0;
            if (totalExpense.compareTo(BigDecimal.ZERO) > 0) {
                pct = amount.multiply(BigDecimal.valueOf(100))
                        .divide(totalExpense, 1, RoundingMode.HALF_UP)
                        .doubleValue();
            }
            expenseByCategory.add(new CategoryBreakdownItem(categoryId, categoryName, categoryIcon, amount, pct));
        }

        // Last 6 months Income vs Expense comparison
        List<MonthlyComparisonItem> monthlyComparison = new ArrayList<>(6);
        for (int i = 5; i >= 0; i--) {
            YearMonth m = ym.minusMonths(i);
            LocalDate mFrom = m.atDay(1);
            LocalDate mTo = m.atEndOfMonth();
            BigDecimal inc = nvl(txRepo.sumByUserAndTypeAndPeriod(userId, TransactionType.INCOME, mFrom, mTo));
            BigDecimal exp = nvl(txRepo.sumByUserAndTypeAndPeriod(userId, TransactionType.EXPENSE, mFrom, mTo));
            monthlyComparison.add(new MonthlyComparisonItem(m.toString(), inc, exp));
        }

        // Budget alerts for the selected month
        List<BudgetResponse> budgetAlerts = budgetService.listByMonth(userId, ym.toString()).stream()
                .filter(BudgetResponse::alertTriggered)
                .sorted(Comparator.comparingDouble(BudgetResponse::usagePercent).reversed())
                .toList();

        return new DashboardResponse(
                ym.toString(),
                totalIncome,
                totalExpense,
                balance,
                expenseByCategory,
                monthlyComparison,
                budgetAlerts
        );
    }

    private BigDecimal nvl(BigDecimal v) {
        return v != null ? v : BigDecimal.ZERO;
    }

    private YearMonth parseYearMonth(String periodMonth) {
        if (periodMonth == null || periodMonth.isBlank()) {
            return YearMonth.now();
        }
        try {
            return YearMonth.parse(periodMonth.trim());
        } catch (Exception ex) {
            throw new BadRequestException("Định dạng tháng không hợp lệ (cần YYYY-MM)");
        }
    }
}
