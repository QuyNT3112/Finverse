package com.finverse.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Configuration for real-time bank balance-change ingestion via Webhook (SePay, Casso)
 * or Email/SMS parser forwarding into DRAFT transactions.
 */
@Entity
@Table(name = "bank_webhook_configs",
       indexes = {
           @Index(name = "idx_webhook_user", columnList = "user_id"),
           @Index(name = "idx_webhook_secret", columnList = "webhook_secret", unique = true)
       })
public class BankWebhookConfig {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "config_id")
    private Long configId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(name = "provider", nullable = false, length = 20)
    private WebhookProvider provider;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "webhook_secret", nullable = false, unique = true, length = 80)
    private String webhookSecret;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "target_wallet_id")
    private Wallet targetWallet;

    @Column(name = "is_active", nullable = false)
    private Boolean isActive = true;

    @Column(name = "synced_count", nullable = false)
    private Long syncedCount = 0L;

    @Column(name = "last_synced_at")
    private LocalDateTime lastSyncedAt;

    @Column(name = "imap_host", length = 100)
    private String imapHost = "imap.gmail.com";

    @Column(name = "imap_email", length = 150)
    private String imapEmail;

    @Column(name = "imap_app_password", length = 255)
    private String imapAppPassword;

    @Column(name = "imap_sender_filter", length = 250)
    private String imapSenderFilter;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    public BankWebhookConfig() {}

    @PrePersist
    void onCreate() {
        if (this.createdAt == null) this.createdAt = LocalDateTime.now();
        if (this.isActive == null) this.isActive = true;
        if (this.syncedCount == null) this.syncedCount = 0L;
    }

    public Long getConfigId() { return configId; }
    public void setConfigId(Long configId) { this.configId = configId; }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }

    public WebhookProvider getProvider() { return provider; }
    public void setProvider(WebhookProvider provider) { this.provider = provider; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getWebhookSecret() { return webhookSecret; }
    public void setWebhookSecret(String webhookSecret) { this.webhookSecret = webhookSecret; }

    public Wallet getTargetWallet() { return targetWallet; }
    public void setTargetWallet(Wallet targetWallet) { this.targetWallet = targetWallet; }

    public Boolean getIsActive() { return isActive; }
    public void setIsActive(Boolean isActive) { this.isActive = isActive; }

    public Long getSyncedCount() { return syncedCount; }
    public void setSyncedCount(Long syncedCount) { this.syncedCount = syncedCount; }

    public LocalDateTime getLastSyncedAt() { return lastSyncedAt; }
    public void setLastSyncedAt(LocalDateTime lastSyncedAt) { this.lastSyncedAt = lastSyncedAt; }

    public String getImapHost() { return imapHost; }
    public void setImapHost(String imapHost) { this.imapHost = imapHost; }

    public String getImapEmail() { return imapEmail; }
    public void setImapEmail(String imapEmail) { this.imapEmail = imapEmail; }

    public String getImapAppPassword() { return imapAppPassword; }
    public void setImapAppPassword(String imapAppPassword) { this.imapAppPassword = imapAppPassword; }

    public String getImapSenderFilter() { return imapSenderFilter; }
    public void setImapSenderFilter(String imapSenderFilter) { this.imapSenderFilter = imapSenderFilter; }

    public LocalDateTime getCreatedAt() { return createdAt; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof BankWebhookConfig other)) return false;
        return configId != null && Objects.equals(configId, other.configId);
    }

    @Override
    public int hashCode() { return getClass().hashCode(); }

    public enum WebhookProvider {
        SEPAY, CASSO, GMAIL_IMAP, CUSTOM
    }
}
