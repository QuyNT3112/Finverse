package com.finverse;

import com.finverse.dto.budget.CreateBudgetRequest;
import com.finverse.dto.dashboard.DashboardResponse;
import com.finverse.dto.goal.CreateSavingGoalRequest;
import com.finverse.dto.goal.SavingGoalResponse;
import com.finverse.dto.transaction.CreateTransactionRequest;
import com.finverse.entity.Category;
import com.finverse.entity.TransactionType;
import com.finverse.entity.User;
import com.finverse.repository.AiLogAlertRepository;
import com.finverse.repository.CategoryRepository;
import com.finverse.repository.UserRepository;
import com.finverse.service.BudgetService;
import com.finverse.service.DashboardService;
import com.finverse.service.SavingGoalService;
import com.finverse.service.TransactionService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.CleanupMode;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class Phase3DashboardBudgetGoalTests {

    @TempDir(cleanup = CleanupMode.NEVER)
    static Path tempDir;

    @DynamicPropertySource
    static void sqliteProps(DynamicPropertyRegistry registry) {
        registry.add("SQLITE_DB_PATH", () -> tempDir.resolve("test_finverse.db").toString());
    }

    @Autowired UserRepository userRepo;
    @Autowired CategoryRepository categoryRepo;
    @Autowired TransactionService txService;
    @Autowired BudgetService budgetService;
    @Autowired SavingGoalService goalService;
    @Autowired DashboardService dashboardService;
    @Autowired AiLogAlertRepository alertRepo;

    @Test
    void phase3DeterministicDashboardBudgetAlertsAndSavingGoals() {
        User user = userRepo.save(new User("phase3@finverse.dev", "hash", "Phase 3 Tester"));
        Category food = categoryRepo.save(new Category(user, "Ăn uống", TransactionType.EXPENSE, "🍜"));
        Category salary = categoryRepo.save(new Category(user, "Lương", TransactionType.INCOME, "💰"));

        YearMonth ym = YearMonth.now();
        LocalDate txDate = ym.atDay(10);

        budgetService.create(user.getUserId(), new CreateBudgetRequest(
                food.getCategoryId(), ym.toString(), new BigDecimal("1000000"), 90));

        txService.create(user.getUserId(), new CreateTransactionRequest(
                txDate, new BigDecimal("5000000"), TransactionType.INCOME, "Lương tháng", salary.getCategoryId()));
        txService.create(user.getUserId(), new CreateTransactionRequest(
                txDate, new BigDecimal("950000"), TransactionType.EXPENSE, "Ăn trưa", food.getCategoryId()));

        DashboardResponse dashboard = dashboardService.getSummary(user.getUserId(), ym.toString());
        assertEquals(0, new BigDecimal("5000000").compareTo(dashboard.totalIncome()));
        assertEquals(0, new BigDecimal("950000").compareTo(dashboard.totalExpense()));
        assertEquals(0, new BigDecimal("4050000").compareTo(dashboard.balance()));
        assertEquals(1, dashboard.budgetAlerts().size());
        assertEquals("DANGER", dashboard.budgetAlerts().get(0).statusLevel());

        assertFalse(alertRepo.findByUser_UserIdAndLogTypeOrderByCreatedAtDesc(
                user.getUserId(), com.finverse.entity.AiLogAlert.LogType.ALERT).isEmpty());

        SavingGoalResponse goal = goalService.create(user.getUserId(), new CreateSavingGoalRequest(
                "Quỹ dự phòng",
                new BigDecimal("12000000"),
                new BigDecimal("2000000"),
                LocalDate.now().plusMonths(5)
        ));
        assertEquals(0, new BigDecimal("2000000").compareTo(goal.monthlyRequiredAmount()));
        assertFalse(goal.completed());
    }
}
