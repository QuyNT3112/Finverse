package com.finverse.dto.shared;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateSharedGroupRequest(
        @NotBlank(message = "Tên nhóm không được để trống")
        @Size(max = 120)
        String name,
        @Size(max = 300)
        String description,
        Long linkedWalletId
) {}
