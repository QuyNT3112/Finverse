package com.finverse.dto.transaction;

import com.finverse.entity.TransactionType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record UpdateTransactionRequest(
    LocalDate txDate,

    @DecimalMin(value = "0.01", message = "Số tiền phải lớn hơn 0")
    BigDecimal amount,

    TransactionType type,

    @Size(max = 500)
    String note,

    Long categoryId,

    Long walletId
) {
    public UpdateTransactionRequest(LocalDate txDate, BigDecimal amount, TransactionType type, String note, Long categoryId) {
        this(txDate, amount, type, note, categoryId, null);
    }
}
