package com.finverse.dto.webhook;

import java.math.BigDecimal;

/**
 * Flexible incoming payload supporting SePay, Casso, and raw Email/SMS balance-change text.
 */
public record BankWebhookPayload(
        // SePay fields
        String gateway,
        String transactionDate,
        String transferType,
        BigDecimal transferAmount,
        String content,
        String referenceCode,

        // Casso / generic fields
        BigDecimal amount,
        String description,
        String when,

        // Email / SMS raw text fields
        String rawText,
        String subject,
        String sender
) {}
