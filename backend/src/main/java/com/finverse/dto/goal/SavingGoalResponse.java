package com.finverse.dto.goal;

import java.math.BigDecimal;
import java.time.LocalDate;

public record SavingGoalResponse(
        Long goalId,
        String goalName,
        BigDecimal targetAmount,
        BigDecimal currentAmount,
        BigDecimal remainingAmount,
        double progressPercent,
        LocalDate deadline,
        long remainingMonths,
        BigDecimal monthlyRequiredAmount,
        boolean completed
) {}
