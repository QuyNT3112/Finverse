package com.finverse.dto.tag;

import java.math.BigDecimal;
import java.time.LocalDate;

public record TagResponse(
        Long tagId,
        String name,
        String color,
        String campaignName,
        BigDecimal budgetAmount,
        LocalDate startDate,
        LocalDate endDate,
        BigDecimal totalIncome,
        BigDecimal totalExpense,
        long transactionCount
) {}
