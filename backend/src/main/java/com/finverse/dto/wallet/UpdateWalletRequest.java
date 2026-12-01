package com.finverse.dto.wallet;

import com.finverse.entity.Wallet.WalletType;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record UpdateWalletRequest(
        @Size(max = 100)
        String name,

        WalletType walletType,

        BigDecimal balance,

        @Size(max = 20)
        String icon,

        Boolean isDefault,

        BigDecimal creditLimit,
        Integer statementDay,
        Integer dueDay
) {}
