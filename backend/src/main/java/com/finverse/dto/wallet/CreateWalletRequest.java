package com.finverse.dto.wallet;

import com.finverse.entity.Wallet.WalletType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CreateWalletRequest(
        @NotBlank(message = "Tên ví không được để trống")
        @Size(max = 100)
        String name,

        @NotNull(message = "Loại ví không được để trống")
        WalletType walletType,

        BigDecimal initialBalance,

        @Size(max = 20)
        String icon,

        Boolean isDefault,

        BigDecimal creditLimit,
        Integer statementDay,
        Integer dueDay
) {}
