package com.finverse.dto.transaction;

import com.finverse.entity.TransactionType;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record CreateTransactionRequest(
    @NotNull(message = "Ngày giao dịch không được để trống")
    LocalDate txDate,

    @NotNull(message = "Số tiền không được để trống")
    @DecimalMin(value = "0.01", message = "Số tiền phải lớn hơn 0")
    BigDecimal amount,

    @NotNull(message = "Loại giao dịch không được để trống")
    TransactionType type,

    @Size(max = 500, message = "Ghi chú không được quá 500 ký tự")
    String note,

    Long categoryId,

    Long walletId,

    List<Long> tagIds
) {
    public CreateTransactionRequest(LocalDate txDate, BigDecimal amount, TransactionType type, String note, Long categoryId) {
        this(txDate, amount, type, note, categoryId, null, null);
    }

    public CreateTransactionRequest(LocalDate txDate, BigDecimal amount, TransactionType type, String note, Long categoryId, Long walletId) {
        this(txDate, amount, type, note, categoryId, walletId, null);
    }
}
