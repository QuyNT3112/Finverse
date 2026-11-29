package com.finverse.entity;

import jakarta.persistence.*;
import java.util.Objects;

/**
 * Category entity – per-user income/expense categories.
 * Default categories are seeded on user registration.
 */
@Entity
@Table(name = "categories",
       uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "name", "type"}))
public class Category {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "category_id")
    private Long categoryId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 10)
    private TransactionType type;

    @Column(name = "icon", length = 50)
    private String icon;

    public Category() {}

    public Category(User user, String name, TransactionType type, String icon) {
        this.user = user;
        this.name = name;
        this.type = type;
        this.icon = icon;
    }

    // ── Getters & Setters ──────────────────────────────────────────────

    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public TransactionType getType() { return type; }
    public void setType(TransactionType type) { this.type = type; }

    public String getIcon() { return icon; }
    public void setIcon(String icon) { this.icon = icon; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Category other)) return false;
        return categoryId != null && Objects.equals(categoryId, other.categoryId);
    }

    @Override
    public int hashCode() { return getClass().hashCode(); }
}
