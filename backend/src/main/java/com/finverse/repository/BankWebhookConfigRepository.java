package com.finverse.repository;

import com.finverse.entity.BankWebhookConfig;
import com.finverse.entity.BankWebhookConfig.WebhookProvider;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BankWebhookConfigRepository extends JpaRepository<BankWebhookConfig, Long> {
    List<BankWebhookConfig> findByUser_UserIdOrderByCreatedAtDesc(Long userId);
    Optional<BankWebhookConfig> findByUser_UserIdAndConfigId(Long userId, Long configId);
    Optional<BankWebhookConfig> findByWebhookSecretAndIsActiveTrue(String webhookSecret);
    List<BankWebhookConfig> findByProviderAndIsActiveTrueAndImapEmailIsNotNullAndImapAppPasswordIsNotNull(WebhookProvider provider);
}
