package com.finverse.dto.file;

import com.finverse.entity.TransactionType;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Intermediate parsed row from CSV, Excel, or OCR before persisting as a DRAFT Transaction.
 */
public record ParsedTransactionRow(
    LocalDate txDate,
    BigDecimal amount,
    TransactionType type,
    String note
) {}
