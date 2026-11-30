package com.finverse.service;

import com.finverse.dto.budget.*;
import com.finverse.entity.*;
import com.finverse.entity.AiLogAlert.LogType;
import com.finverse.exception.BadRequestException;
import com.finverse.exception.DuplicateResourceException;
import com.finverse.exception.ResourceNotFoundException;
import com.finverse.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

@Service
public class BudgetService {

    private final BudgetRepository budgetRepo;
    private final CategoryRepository categoryRepo;
    private final TransactionRepository txRepo;
    private final UserRepository userRepo;
    private final AiLogAlertRepository alertRepo;

    public BudgetService(BudgetRepository budgetRepo,
                         CategoryRepository categoryRepo,
                         TransactionRepository txRepo,
                         UserRepository userRepo,
                         AiLogAlertRepository alertRepo) {
        this.budgetRepo = budgetRepo;
        this.categoryRepo = categoryRepo;
        this.txRepo = txRepo;
        this.userRepo = userRepo;
        this.alertRepo = alertRepo;
    }

    @Transactional(readOnly = true)
    public List<BudgetResponse> listByMonth(Long userId, String periodMonth) {
        YearMonth ym = parseYearMonth(periodMonth);
        LocalDate from = ym.atDay(1);
        LocalDate to = ym.atEndOfMonth();

        return budgetRepo.findByUser_UserIdAndPeriodMonthOrderByCategory_NameAsc(userId, ym.toString())
                .stream()
                .map(b -> toResponse(userId, b, from, to))
                .toList();
    }

    @Transactional
    public BudgetResponse create(Long userId, CreateBudgetRequest req) {
        User user = userRepo.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Người dùng không tồn tại"));

        Category category = categoryRepo.findByUser_UserIdAndCategoryId(userId, req.categoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Danh mục không tồn tại hoặc không thuộc về bạn"));

        if (category.getType() != TransactionType.EXPENSE) {
            throw new BadRequestException("Chỉ có thể đặt ngân sách cho danh mục Chi tiêu (EXPENSE)");
        }

        YearMonth ym = parseYearMonth(req.periodMonth());
        String monthStr = ym.toString();

        if (budgetRepo.findByUser_UserIdAndCategory_CategoryIdAndPeriodMonth(userId, category.getCategoryId(), monthStr).isPresent()) {
            throw new DuplicateResourceException("Ngân sách cho danh mục '" + category.getName() + "' trong tháng " + monthStr + " đã tồn tại");
        }

        Budget budget = new Budget();
        budget.setUser(user);
        budget.setCategory(category);
        budget.setPeriodMonth(monthStr);
        budget.setLimitAmount(req.limitAmount());
        budget.setAlertThreshold(req.alertThreshold() != null ? req.alertThreshold() : 90);

        Budget saved = budgetRepo.save(budget);
        BudgetResponse response = toResponse(userId, saved, ym.atDay(1), ym.atEndOfMonth());
        recordAlertIfNeeded(user, saved, response);
        return response;
    }

    @Transactional
    public BudgetResponse update(Long userId, Long budgetId, UpdateBudgetRequest req) {
        Budget budget = budgetRepo.findByUser_UserIdAndBudgetId(userId, budgetId)
                .orElseThrow(() -> new ResourceNotFoundException("Ngân sách không tồn tại hoặc không thuộc về bạn"));

        if (req.limitAmount() != null) {
            budget.setLimitAmount(req.limitAmount());
        }
        if (req.alertThreshold() != null) {
            budget.setAlertThreshold(req.alertThreshold());
        }

        Budget saved = budgetRepo.save(budget);
        YearMonth ym = parseYearMonth(saved.getPeriodMonth());
        BudgetResponse response = toResponse(userId, saved, ym.atDay(1), ym.atEndOfMonth());
        recordAlertIfNeeded(saved.getUser(), saved, response);
        return response;
    }

    @Transactional
    public void delete(Long userId, Long budgetId) {
        Budget budget = budgetRepo.findByUser_UserIdAndBudgetId(userId, budgetId)
                .orElseThrow(() -> new ResourceNotFoundException("Ngân sách không tồn tại hoặc không thuộc về bạn"));
        budgetRepo.delete(budget);
    }

    @Transactional
    public void checkAndRecordAlerts(Long userId, Long categoryId, LocalDate txDate) {
        if (categoryId == null || txDate == null) return;
        YearMonth ym = YearMonth.from(txDate);
        budgetRepo.findByUser_UserIdAndCategory_CategoryIdAndPeriodMonth(userId, categoryId, ym.toString())
                .ifPresent(budget -> {
                    BudgetResponse res = toResponse(userId, budget, ym.atDay(1), ym.atEndOfMonth());
                    recordAlertIfNeeded(budget.getUser(), budget, res);
                });
    }

    @Transactional(readOnly = true)
    public List<AlertLogResponse> listAlerts(Long userId) {
        return alertRepo.findByUser_UserIdAndLogTypeOrderByCreatedAtDesc(userId, LogType.ALERT)
                .stream()
                .map(a -> new AlertLogResponse(
                        a.getLogId(),
                        a.getLogType(),
                        a.getPromptOrTrigger(),
                        a.getResponseContent(),
                        a.getCreatedAt()
                ))
                .toList();
    }

    @Transactional
    public List<BudgetResponse> copyFromPreviousMonth(Long userId, String targetMonth) {
        YearMonth targetYm = parseYearMonth(targetMonth);
        YearMonth prevYm = targetYm.minusMonths(1);
        List<Budget> prevBudgets = budgetRepo.findByUser_UserIdAndPeriodMonthOrderByCategory_NameAsc(userId, prevYm.toString());
        if (prevBudgets.isEmpty()) {
            return listByMonth(userId, targetYm.toString());
        }
        for (Budget prev : prevBudgets) {
            boolean exists = budgetRepo
                    .findByUser_UserIdAndCategory_CategoryIdAndPeriodMonth(
                            userId, prev.getCategory().getCategoryId(), targetYm.toString())
                    .isPresent();
            if (!exists) {
                Budget copy = new Budget();
                copy.setUser(prev.getUser());
                copy.setCategory(prev.getCategory());
                copy.setPeriodMonth(targetYm.toString());
                copy.setLimitAmount(prev.getLimitAmount());
                copy.setAlertThreshold(prev.getAlertThreshold());
                budgetRepo.save(copy);
            }
        }
        return listByMonth(userId, targetYm.toString());
    }

    private void recordAlertIfNeeded(User user, Budget budget, BudgetResponse res) {
        if (!res.alertTriggered()) return;

        String levelKey = res.usagePercent() >= 100.0 ? "EXCEEDED" : "THRESHOLD";
        String triggerKey = "BUDGET_" + levelKey + ":" + budget.getCategory().getCategoryId() + ":" + budget.getPeriodMonth();

        if (!alertRepo.existsAlertByTrigger(user.getUserId(), LogType.ALERT, triggerKey)) {
            String msg = String.format(
                    "Cảnh báo ngân sách [%s] tháng %s: Đã chi %,.0f đ / %,.0f đ (%.1f%%, ngưỡng %d%%).",
                    budget.getCategory().getName(),
                    budget.getPeriodMonth(),
                    res.spentAmount(),
                    res.limitAmount(),
                    res.usagePercent(),
                    res.alertThreshold()
            );
            alertRepo.save(new AiLogAlert(user, LogType.ALERT, triggerKey, msg));
        }
    }

    private BudgetResponse toResponse(Long userId, Budget b, LocalDate from, LocalDate to) {
        BigDecimal spent = txRepo.sumConfirmedExpenseForCategoryAndPeriod(
                userId, b.getCategory().getCategoryId(), from, to);
        if (spent == null) spent = BigDecimal.ZERO;

        double usagePercent = 0.0;
        if (b.getLimitAmount().compareTo(BigDecimal.ZERO) > 0) {
            usagePercent = spent.multiply(BigDecimal.valueOf(100))
                    .divide(b.getLimitAmount(), 1, RoundingMode.HALF_UP)
                    .doubleValue();
        }

        int threshold = b.getAlertThreshold() != null ? b.getAlertThreshold() : 90;
        String statusLevel;
        if (usagePercent >= threshold) {
            statusLevel = "DANGER";
        } else if (usagePercent >= 75.0) {
            statusLevel = "WARNING";
        } else {
            statusLevel = "SAFE";
        }

        BigDecimal projectedSpent = spent;
        Integer estimatedDaysToLimit = null;
        YearMonth budgetYm = YearMonth.from(from);
        YearMonth nowYm = YearMonth.now();
        if (budgetYm.equals(nowYm) && spent.compareTo(BigDecimal.ZERO) > 0) {
            int dayOfMonth = Math.max(1, LocalDate.now().getDayOfMonth());
            int daysInMonth = budgetYm.lengthOfMonth();
            projectedSpent = spent.multiply(BigDecimal.valueOf(daysInMonth))
                    .divide(BigDecimal.valueOf(dayOfMonth), 0, RoundingMode.HALF_UP);
            if (spent.compareTo(b.getLimitAmount()) < 0) {
                BigDecimal dailyRate = spent.divide(BigDecimal.valueOf(dayOfMonth), 2, RoundingMode.HALF_UP);
                if (dailyRate.compareTo(BigDecimal.ZERO) > 0) {
                    BigDecimal remaining = b.getLimitAmount().subtract(spent);
                    estimatedDaysToLimit = remaining.divide(dailyRate, 0, RoundingMode.CEILING).intValue();
                }
            } else {
                estimatedDaysToLimit = 0;
            }
        }

        return new BudgetResponse(
                b.getBudgetId(),
                b.getCategory().getCategoryId(),
                b.getCategory().getName(),
                b.getCategory().getIcon(),
                b.getPeriodMonth(),
                b.getLimitAmount(),
                spent,
                usagePercent,
                threshold,
                statusLevel,
                usagePercent >= threshold,
                projectedSpent,
                estimatedDaysToLimit
        );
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
