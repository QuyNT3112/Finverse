package com.finverse.dto.shared;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record SettleUpRequest(
        @NotNull Long fromUserId,
        @NotNull Long toUserId,
        @NotNull @DecimalMin("0.01") BigDecimal amount,
        String note
) {}
