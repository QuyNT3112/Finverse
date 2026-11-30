package com.finverse.dto.budget;

import java.math.BigDecimal;

public record BudgetResponse(
        Long budgetId,
        Long categoryId,
        String categoryName,
        String categoryIcon,
        String periodMonth,
        BigDecimal limitAmount,
        BigDecimal spentAmount,
        double usagePercent,
        int alertThreshold,
        String statusLevel,
        boolean alertTriggered,
        BigDecimal projectedSpent,
        Integer estimatedDaysToLimit
) {}
