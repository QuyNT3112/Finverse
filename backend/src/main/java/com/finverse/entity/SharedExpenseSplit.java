package com.finverse.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.Objects;

@Entity
@Table(name = "shared_expense_splits")
public class SharedExpenseSplit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "split_id")
    private Long splitId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "expense_id", nullable = false)
    private SharedExpense expense;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "share_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal shareAmount;

    @Column(name = "percentage", precision = 5, scale = 2)
    private BigDecimal percentage;

    public SharedExpenseSplit() {}

    public Long getSplitId() { return splitId; }
    public void setSplitId(Long splitId) { this.splitId = splitId; }

    public SharedExpense getExpense() { return expense; }
    public void setExpense(SharedExpense expense) { this.expense = expense; }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }

    public BigDecimal getShareAmount() { return shareAmount; }
    public void setShareAmount(BigDecimal shareAmount) { this.shareAmount = shareAmount; }

    public BigDecimal getPercentage() { return percentage; }
    public void setPercentage(BigDecimal percentage) { this.percentage = percentage; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof SharedExpenseSplit other)) return false;
        return splitId != null && Objects.equals(splitId, other.splitId);
    }

    @Override
    public int hashCode() { return getClass().hashCode(); }
}
