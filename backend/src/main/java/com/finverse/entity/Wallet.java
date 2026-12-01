package com.finverse.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Wallet / Account entity representing a user's money source
 * (Cash, Bank Account, E-Wallet, Credit Card).
 */
@Entity
@Table(name = "wallets",
       indexes = @Index(name = "idx_wallet_user", columnList = "user_id"))
public class Wallet {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "wallet_id")
    private Long walletId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "wallet_type", nullable = false, length = 20)
    private WalletType walletType;

    @Column(name = "balance", nullable = false, precision = 19, scale = 2)
    private BigDecimal balance = BigDecimal.ZERO;

    @Column(name = "icon", length = 20)
    private String icon = "💳";

    @Column(name = "is_default", nullable = false)
    private Boolean isDefault = false;

    @Column(name = "credit_limit", precision = 19, scale = 2)
    private BigDecimal creditLimit;

    @Column(name = "statement_day")
    private Integer statementDay;

    @Column(name = "due_day")
    private Integer dueDay;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    public Wallet() {}

    public Wallet(User user, String name, WalletType walletType, BigDecimal balance, String icon, boolean isDefault) {
        this.user = user;
        this.name = name;
        this.walletType = walletType;
        this.balance = balance != null ? balance : BigDecimal.ZERO;
        this.icon = icon;
        this.isDefault = isDefault;
        this.createdAt = LocalDateTime.now();
    }

    @PrePersist
    void onCreate() {
        if (this.createdAt == null) this.createdAt = LocalDateTime.now();
        if (this.balance == null) this.balance = BigDecimal.ZERO;
        if (this.isDefault == null) this.isDefault = false;
    }

    public Long getWalletId() { return walletId; }
    public void setWalletId(Long walletId) { this.walletId = walletId; }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public WalletType getWalletType() { return walletType; }
    public void setWalletType(WalletType walletType) { this.walletType = walletType; }

    public BigDecimal getBalance() { return balance; }
    public void setBalance(BigDecimal balance) { this.balance = balance; }

    public String getIcon() { return icon; }
    public void setIcon(String icon) { this.icon = icon; }

    public Boolean getIsDefault() { return isDefault; }
    public void setIsDefault(Boolean isDefault) { this.isDefault = isDefault; }

    public BigDecimal getCreditLimit() { return creditLimit; }
    public void setCreditLimit(BigDecimal creditLimit) { this.creditLimit = creditLimit; }

    public Integer getStatementDay() { return statementDay; }
    public void setStatementDay(Integer statementDay) { this.statementDay = statementDay; }

    public Integer getDueDay() { return dueDay; }
    public void setDueDay(Integer dueDay) { this.dueDay = dueDay; }

    public LocalDateTime getCreatedAt() { return createdAt; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Wallet other)) return false;
        return walletId != null && Objects.equals(walletId, other.walletId);
    }

    @Override
    public int hashCode() { return getClass().hashCode(); }

    public enum WalletType {
        CASH, BANK, EWALLET, CREDIT_CARD
    }
}
