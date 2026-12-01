package com.finverse.dto.webhook;

import com.finverse.entity.BankWebhookConfig.WebhookProvider;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateWebhookConfigRequest(
        @NotNull(message = "Nhà cung cấp không được để trống")
        WebhookProvider provider,

        @NotBlank(message = "Tên kết nối không được để trống")
        @Size(max = 100)
        String name,

        Long targetWalletId
) {}
