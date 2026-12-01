package com.finverse.dto.wallet;

import com.finverse.entity.Wallet.WalletType;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record WalletResponse(
        Long walletId,
        String name,
        WalletType walletType,
        BigDecimal balance,
        String icon,
        boolean isDefault,
        BigDecimal creditLimit,
        Integer statementDay,
        Integer dueDay,
        BigDecimal creditUsed,
        double utilizationPercent,
        boolean creditAlert,
        LocalDateTime createdAt
) {}
