package com.finverse.dto.wallet;

import java.math.BigDecimal;
import java.util.List;

public record WalletSummaryResponse(
        BigDecimal totalNetWorth,
        List<WalletResponse> wallets
) {}
