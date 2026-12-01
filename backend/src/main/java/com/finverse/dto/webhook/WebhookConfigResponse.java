package com.finverse.dto.webhook;

import com.finverse.entity.BankWebhookConfig.WebhookProvider;
import java.time.LocalDateTime;

public record WebhookConfigResponse(
        Long configId,
        WebhookProvider provider,
        String name,
        String webhookSecret,
        String webhookUrl,
        Long targetWalletId,
        String targetWalletName,
        boolean isActive,
        long syncedCount,
        LocalDateTime lastSyncedAt,
        String imapHost,
        String imapEmail,
        String imapSenderFilter,
        boolean hasImapCredentials,
        LocalDateTime createdAt
) {}
