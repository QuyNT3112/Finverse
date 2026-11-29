package com.finverse.dto.category;

import com.finverse.entity.TransactionType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateCategoryRequest(
    @NotBlank(message = "Tên danh mục không được để trống")
    @Size(max = 100)
    String name,

    @NotNull(message = "Loại danh mục không được để trống")
    TransactionType type,

    @Size(max = 50)
    String icon
) {}
