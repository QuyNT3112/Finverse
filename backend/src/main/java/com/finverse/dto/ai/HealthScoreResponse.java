package com.finverse.dto.ai;

public record HealthScoreResponse(
        String periodMonth,
        int score,
        String grade,
        double savingsRate,
        int budgetsWithinLimit,
        int totalBudgets,
        String advice
) {}
