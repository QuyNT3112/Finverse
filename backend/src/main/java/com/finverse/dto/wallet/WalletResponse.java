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
        LocalDateTime createdAt
) {}
