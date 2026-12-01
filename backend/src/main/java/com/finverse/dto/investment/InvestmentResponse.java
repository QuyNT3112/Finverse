package com.finverse.dto.investment;

import com.finverse.entity.InvestmentAsset.AssetType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record InvestmentResponse(
        Long assetId,
        String name,
        AssetType assetType,
        BigDecimal quantity,
        String unit,
        BigDecimal costBasis,
        BigDecimal currentValue,
        BigDecimal unrealizedPnl,
        double pnlPercent,
        BigDecimal annualInterestRate,
        LocalDate startDate,
        LocalDate maturityDate,
        BigDecimal projectedMaturityValue,
        String note,
        LocalDateTime updatedAt
) {}
