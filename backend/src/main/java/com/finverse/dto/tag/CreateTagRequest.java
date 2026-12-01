package com.finverse.dto.tag;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateTagRequest(
        @NotBlank(message = "Tên thẻ không được để trống")
        @Size(max = 60)
        String name,
        @Size(max = 20)
        String color,
        @Size(max = 120)
        String campaignName,
        BigDecimal budgetAmount,
        LocalDate startDate,
        LocalDate endDate
) {}
