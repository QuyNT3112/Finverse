package com.finverse.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

/**
 * Transaction entity.
 * All financial calculations MUST only use transactions with status = CONFIRMED.
 * DRAFT transactions are excluded from dashboards and budgets.
 */
@Entity
@Table(name = "transactions",
       indexes = {
           @Index(name = "idx_tx_user_status_date", columnList = "user_id, status, tx_date"),
           @Index(name = "idx_tx_user_category",    columnList = "user_id, category_id")
       })
public class Transaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "tx_id")
    private Long txId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private Category category;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "batch_id")
    private ImportBatch batch;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "wallet_id")
    private Wallet wallet;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "target_wallet_id")
    private Wallet targetWallet;

    @Column(name = "tx_date", nullable = false)
    private LocalDate txDate;

    @Column(name = "amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 10)
    private TransactionType type;

    @Column(name = "note", length = 500)
    private String note;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 10)
    private TransactionStatus status;

    @Column(name = "ai_confidence")
    private Double aiConfidence;

    @Column(name = "is_duplicate_warning", nullable = false)
    private Boolean isDuplicateWarning = false;

    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(
        name = "transaction_tags",
        joinColumns = @JoinColumn(name = "tx_id"),
        inverseJoinColumns = @JoinColumn(name = "tag_id")
    )
    private Set<Tag> tags = new HashSet<>();

    public Transaction() {}

    // ── Factory method for manual entry ───────────────────────────────

    public static Transaction manual(User user, LocalDate txDate, BigDecimal amount,
                                      TransactionType type, String note, Category category) {
        Transaction tx = new Transaction();
        tx.user = user;
        tx.txDate = txDate;
        tx.amount = amount;
        tx.type = type;
        tx.note = note;
        tx.category = category;
        tx.status = TransactionStatus.CONFIRMED;
        tx.isDuplicateWarning = false;
        return tx;
    }

    // ── Factory method for imported (draft) transactions ──────────────

    public static Transaction draft(User user, ImportBatch batch, LocalDate txDate,
                                     BigDecimal amount, TransactionType type, String note) {
        Transaction tx = new Transaction();
        tx.user = user;
        tx.batch = batch;
        tx.txDate = txDate;
        tx.amount = amount;
        tx.type = type;
        tx.note = note;
        tx.status = TransactionStatus.DRAFT;
        tx.isDuplicateWarning = false;
        return tx;
    }

    // ── Getters & Setters ──────────────────────────────────────────────

    public Long getTxId() { return txId; }
    public void setTxId(Long txId) { this.txId = txId; }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }

    public Category getCategory() { return category; }
    public void setCategory(Category category) { this.category = category; }

    public ImportBatch getBatch() { return batch; }
    public void setBatch(ImportBatch batch) { this.batch = batch; }

    public LocalDate getTxDate() { return txDate; }
    public void setTxDate(LocalDate txDate) { this.txDate = txDate; }

    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }

    public TransactionType getType() { return type; }
    public void setType(TransactionType type) { this.type = type; }

    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }

    public TransactionStatus getStatus() { return status; }
    public void setStatus(TransactionStatus status) { this.status = status; }

    public Double getAiConfidence() { return aiConfidence; }
    public void setAiConfidence(Double aiConfidence) { this.aiConfidence = aiConfidence; }

    public Boolean getIsDuplicateWarning() { return isDuplicateWarning; }
    public void setIsDuplicateWarning(Boolean isDuplicateWarning) { this.isDuplicateWarning = isDuplicateWarning; }

    public Wallet getWallet() { return wallet; }
    public void setWallet(Wallet wallet) { this.wallet = wallet; }

    public Wallet getTargetWallet() { return targetWallet; }
    public void setTargetWallet(Wallet targetWallet) { this.targetWallet = targetWallet; }

    public Set<Tag> getTags() { return tags; }
    public void setTags(Set<Tag> tags) { this.tags = tags != null ? tags : new HashSet<>(); }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Transaction other)) return false;
        return txId != null && Objects.equals(txId, other.txId);
    }

    @Override
    public int hashCode() { return getClass().hashCode(); }

    // ── Enum ───────────────────────────────────────────────────────────

    public enum TransactionStatus { DRAFT, CONFIRMED }
}
