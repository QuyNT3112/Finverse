package com.finverse.service;

import com.finverse.dto.budget.BudgetResponse;
import com.finverse.dto.dashboard.DashboardResponse;
import com.finverse.dto.dashboard.DashboardResponse.CategoryBreakdownItem;
import com.finverse.dto.dashboard.DashboardResponse.MonthlyComparisonItem;
import com.finverse.dto.dashboard.DashboardResponse.TopExpenseItem;
import com.finverse.dto.wallet.WalletSummaryResponse;
import com.finverse.entity.Transaction.TransactionStatus;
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
    private final WalletService walletService;

    public DashboardService(TransactionRepository txRepo, BudgetService budgetService, WalletService walletService) {
        this.txRepo = txRepo;
        this.budgetService = budgetService;
        this.walletService = walletService;
    }

    @Transactional
    public DashboardResponse getSummary(Long userId, String periodMonth) {
        YearMonth ym = parseYearMonth(periodMonth);
        LocalDate from = ym.atDay(1);
        LocalDate to = ym.atEndOfMonth();

        BigDecimal totalIncome = nvl(txRepo.sumByUserAndTypeAndPeriod(userId, TransactionType.INCOME, from, to));
        BigDecimal totalExpense = nvl(txRepo.sumByUserAndTypeAndPeriod(userId, TransactionType.EXPENSE, from, to));
        BigDecimal balance = totalIncome.subtract(totalExpense);

        // Previous month comparison (MoM)
        YearMonth prevYm = ym.minusMonths(1);
        BigDecimal prevIncome = nvl(txRepo.sumByUserAndTypeAndPeriod(
                userId, TransactionType.INCOME, prevYm.atDay(1), prevYm.atEndOfMonth()));
        BigDecimal prevExpense = nvl(txRepo.sumByUserAndTypeAndPeriod(
                userId, TransactionType.EXPENSE, prevYm.atDay(1), prevYm.atEndOfMonth()));

        double incomeChangePct = calcChangePct(totalIncome, prevIncome);
        double expenseChangePct = calcChangePct(totalExpense, prevExpense);
        double savingsRate = totalIncome.compareTo(BigDecimal.ZERO) > 0
                ? balance.multiply(BigDecimal.valueOf(100))
                        .divide(totalIncome, 1, RoundingMode.HALF_UP)
                        .doubleValue()
                : 0.0;

        // Deterministic end-of-month projected expense
        BigDecimal projectedExpense = totalExpense;
        YearMonth nowYm = YearMonth.now();
        if (ym.equals(nowYm) && totalExpense.compareTo(BigDecimal.ZERO) > 0) {
            int dayOfMonth = Math.max(1, LocalDate.now().getDayOfMonth());
            int daysInMonth = ym.lengthOfMonth();
            projectedExpense = totalExpense
                    .multiply(BigDecimal.valueOf(daysInMonth))
                    .divide(BigDecimal.valueOf(dayOfMonth), 0, RoundingMode.HALF_UP);
        }

        // Top 5 expenses in period
        List<TopExpenseItem> topExpenses = txRepo
                .findTop5ByUser_UserIdAndStatusAndTypeAndTxDateBetweenOrderByAmountDesc(
                        userId, TransactionStatus.CONFIRMED, TransactionType.EXPENSE, from, to)
                .stream()
                .map(t -> new TopExpenseItem(
                        t.getTxId(),
                        t.getTxDate(),
                        t.getAmount(),
                        t.getNote(),
                        t.getCategory() != null ? t.getCategory().getName() : "Chưa phân loại",
                        t.getCategory() != null ? t.getCategory().getIcon() : "📦"
                ))
                .toList();

        // Wallet Net Worth summary
        WalletSummaryResponse walletSummary = walletService.list(userId);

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
                prevIncome,
                prevExpense,
                incomeChangePct,
                expenseChangePct,
                savingsRate,
                projectedExpense,
                walletSummary.totalNetWorth(),
                walletSummary.wallets(),
                topExpenses,
                expenseByCategory,
                monthlyComparison,
                budgetAlerts
        );
    }

    private double calcChangePct(BigDecimal current, BigDecimal previous) {
        if (previous == null || previous.compareTo(BigDecimal.ZERO) == 0) {
            return current != null && current.compareTo(BigDecimal.ZERO) > 0 ? 100.0 : 0.0;
        }
        return current.subtract(previous)
                .multiply(BigDecimal.valueOf(100))
                .divide(previous, 1, RoundingMode.HALF_UP)
                .doubleValue();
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
