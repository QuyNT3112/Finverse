package com.finverse.dto.recurring;

import com.finverse.entity.TransactionType;
import java.math.BigDecimal;

public record RecurringRuleResponse(
        Long ruleId,
        String title,
        BigDecimal amount,
        TransactionType type,
        int dayOfMonth,
        boolean active,
        String lastGeneratedMonth,
        Long categoryId,
        String categoryName,
        String categoryIcon,
        Long walletId,
        String walletName
) {}
