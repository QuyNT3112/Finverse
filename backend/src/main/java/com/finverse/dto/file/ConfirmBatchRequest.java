package com.finverse.dto.file;

import com.finverse.entity.TransactionType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record ConfirmBatchRequest(
    @NotNull(message = "Danh sách giao dịch không được để trống")
    @Valid
    List<DraftItemDecision> items
) {
    public enum DraftAction { KEEP, DISCARD }

    public record DraftItemDecision(
        @NotNull(message = "txId không được để trống")
        Long txId,

        @NotNull(message = "Hành động (KEEP/DISCARD) không được để trống")
        DraftAction action,

        LocalDate txDate,

        @DecimalMin(value = "0.01", message = "Số tiền phải lớn hơn 0")
        BigDecimal amount,

        TransactionType type,

        String note,

        Long categoryId
    ) {}
}
