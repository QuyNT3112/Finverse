package com.finverse.repository;

import com.finverse.entity.Budget;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface BudgetRepository extends JpaRepository<Budget, Long> {
    List<Budget> findByUser_UserIdAndPeriodMonthOrderByCategory_NameAsc(Long userId, String periodMonth);
    Optional<Budget> findByUser_UserIdAndBudgetId(Long userId, Long budgetId);
    Optional<Budget> findByUser_UserIdAndCategory_CategoryIdAndPeriodMonth(Long userId, Long categoryId, String periodMonth);
}
