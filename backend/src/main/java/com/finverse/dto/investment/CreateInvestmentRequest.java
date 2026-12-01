package com.finverse.dto.investment;

import com.finverse.entity.InvestmentAsset.AssetType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateInvestmentRequest(
        @NotBlank(message = "Tên tài sản không được để trống")
        @Size(max = 120)
        String name,

        @NotNull(message = "Loại tài sản không được để trống")
        AssetType assetType,

        BigDecimal quantity,
        @Size(max = 30)
        String unit,

        @NotNull(message = "Giá vốn không được để trống")
        @DecimalMin(value = "0.00")
        BigDecimal costBasis,

        @NotNull(message = "Giá trị hiện tại không được để trống")
        @DecimalMin(value = "0.00")
        BigDecimal currentValue,

        BigDecimal annualInterestRate,
        LocalDate startDate,
        LocalDate maturityDate,
        @Size(max = 500)
        String note
) {}
