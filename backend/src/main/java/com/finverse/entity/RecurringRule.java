package com.finverse.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Recurring transaction template (e.g., Monthly Rent, Salary, Internet, Netflix).
 * Generates DRAFT transactions when due so the user always reviews before confirming.
 */
@Entity
@Table(name = "recurring_rules",
       indexes = @Index(name = "idx_recurring_user", columnList = "user_id"))
public class RecurringRule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "rule_id")
    private Long ruleId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private Category category;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "wallet_id")
    private Wallet wallet;

    @Column(name = "title", nullable = false, length = 150)
    private String title;

    @Column(name = "amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 10)
    private TransactionType type;

    @Column(name = "day_of_month", nullable = false)
    private Integer dayOfMonth = 1;

    @Column(name = "active", nullable = false)
    private Boolean active = true;

    @Column(name = "last_generated_month", length = 7)
    private String lastGeneratedMonth;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    public RecurringRule() {}

    @PrePersist
    void onCreate() {
        if (this.createdAt == null) this.createdAt = LocalDateTime.now();
        if (this.active == null) this.active = true;
        if (this.dayOfMonth == null) this.dayOfMonth = 1;
    }

    public Long getRuleId() { return ruleId; }
    public void setRuleId(Long ruleId) { this.ruleId = ruleId; }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }

    public Category getCategory() { return category; }
    public void setCategory(Category category) { this.category = category; }

    public Wallet getWallet() { return wallet; }
    public void setWallet(Wallet wallet) { this.wallet = wallet; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }

    public TransactionType getType() { return type; }
    public void setType(TransactionType type) { this.type = type; }

    public Integer getDayOfMonth() { return dayOfMonth; }
    public void setDayOfMonth(Integer dayOfMonth) { this.dayOfMonth = dayOfMonth; }

    public Boolean getActive() { return active; }
    public void setActive(Boolean active) { this.active = active; }

    public String getLastGeneratedMonth() { return lastGeneratedMonth; }
    public void setLastGeneratedMonth(String lastGeneratedMonth) { this.lastGeneratedMonth = lastGeneratedMonth; }

    public LocalDateTime getCreatedAt() { return createdAt; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof RecurringRule other)) return false;
        return ruleId != null && Objects.equals(ruleId, other.ruleId);
    }

    @Override
    public int hashCode() { return getClass().hashCode(); }
}
