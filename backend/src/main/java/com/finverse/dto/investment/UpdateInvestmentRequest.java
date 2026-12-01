package com.finverse.dto.investment;

import com.finverse.entity.InvestmentAsset.AssetType;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record UpdateInvestmentRequest(
        @Size(max = 120)
        String name,
        AssetType assetType,
        BigDecimal quantity,
        @Size(max = 30)
        String unit,
        BigDecimal costBasis,
        BigDecimal currentValue,
        BigDecimal annualInterestRate,
        LocalDate startDate,
        LocalDate maturityDate,
        @Size(max = 500)
        String note
) {}
