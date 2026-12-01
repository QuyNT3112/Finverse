package com.finverse.dto.transaction;

import com.finverse.entity.Transaction.TransactionStatus;
import com.finverse.entity.TransactionType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record TransactionResponse(
    Long txId,
    LocalDate txDate,
    BigDecimal amount,
    TransactionType type,
    String note,
    TransactionStatus status,
    Double aiConfidence,
    Boolean isDuplicateWarning,
    Long categoryId,
    String categoryName,
    String categoryIcon,
    Long batchId,
    Long walletId,
    String walletName,
    String walletIcon,
    Long targetWalletId,
    String targetWalletName,
    List<TagRef> tags
) {
    public record TagRef(Long tagId, String name, String color) {}
}
