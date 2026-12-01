package com.finverse.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Debt / Loan entity for tracking payables (DEBT: I owe) and receivables (LOAN: owed to me),
 * including interest rate and installment schedules.
 */
@Entity
@Table(name = "debt_loans",
       indexes = @Index(name = "idx_debt_user_status", columnList = "user_id, status"))
public class DebtLoan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "debt_id")
    private Long debtId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 10)
    private DebtType type;

    @Column(name = "counterparty_name", nullable = false, length = 120)
    private String counterpartyName;

    @Column(name = "principal_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal principalAmount;

    @Column(name = "remaining_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal remainingAmount;

    @Column(name = "interest_rate", precision = 5, scale = 2)
    private BigDecimal interestRate = BigDecimal.ZERO;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "due_date")
    private LocalDate dueDate;

    @Column(name = "installment_months")
    private Integer installmentMonths;

    @Column(name = "monthly_payment", precision = 19, scale = 2)
    private BigDecimal monthlyPayment;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 15)
    private DebtStatus status = DebtStatus.ACTIVE;

    @Column(name = "note", length = 500)
    private String note;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "wallet_id")
    private Wallet wallet;

    @Column(name = "last_reminded_date")
    private LocalDate lastRemindedDate;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    public DebtLoan() {}

    @PrePersist
    void onCreate() {
        if (this.createdAt == null) this.createdAt = LocalDateTime.now();
        if (this.status == null) this.status = DebtStatus.ACTIVE;
        if (this.interestRate == null) this.interestRate = BigDecimal.ZERO;
    }

    public Long getDebtId() { return debtId; }
    public void setDebtId(Long debtId) { this.debtId = debtId; }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }

    public DebtType getType() { return type; }
    public void setType(DebtType type) { this.type = type; }

    public String getCounterpartyName() { return counterpartyName; }
    public void setCounterpartyName(String counterpartyName) { this.counterpartyName = counterpartyName; }

    public BigDecimal getPrincipalAmount() { return principalAmount; }
    public void setPrincipalAmount(BigDecimal principalAmount) { this.principalAmount = principalAmount; }

    public BigDecimal getRemainingAmount() { return remainingAmount; }
    public void setRemainingAmount(BigDecimal remainingAmount) { this.remainingAmount = remainingAmount; }

    public BigDecimal getInterestRate() { return interestRate; }
    public void setInterestRate(BigDecimal interestRate) { this.interestRate = interestRate; }

    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }

    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }

    public Integer getInstallmentMonths() { return installmentMonths; }
    public void setInstallmentMonths(Integer installmentMonths) { this.installmentMonths = installmentMonths; }

    public BigDecimal getMonthlyPayment() { return monthlyPayment; }
    public void setMonthlyPayment(BigDecimal monthlyPayment) { this.monthlyPayment = monthlyPayment; }

    public DebtStatus getStatus() { return status; }
    public void setStatus(DebtStatus status) { this.status = status; }

    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }

    public Wallet getWallet() { return wallet; }
    public void setWallet(Wallet wallet) { this.wallet = wallet; }

    public LocalDate getLastRemindedDate() { return lastRemindedDate; }
    public void setLastRemindedDate(LocalDate lastRemindedDate) { this.lastRemindedDate = lastRemindedDate; }

    public LocalDateTime getCreatedAt() { return createdAt; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof DebtLoan other)) return false;
        return debtId != null && Objects.equals(debtId, other.debtId);
    }

    @Override
    public int hashCode() { return getClass().hashCode(); }

    public enum DebtType {
        DEBT, // I owe someone
        LOAN  // Someone owes me
    }

    public enum DebtStatus {
        ACTIVE, PAID
    }
}
