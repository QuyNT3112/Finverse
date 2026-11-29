package com.finverse.dto.category;

import com.finverse.entity.TransactionType;

public record CategoryResponse(
    Long categoryId,
    String name,
    TransactionType type,
    String icon
) {}
