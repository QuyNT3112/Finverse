package com.finverse.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Membership & RBAC role (OWNER, EDITOR, VIEWER) in a SharedGroup.
 */
@Entity
@Table(name = "shared_group_members",
       uniqueConstraints = @UniqueConstraint(name = "uk_group_member", columnNames = {"group_id", "user_id"}),
       indexes = @Index(name = "idx_member_user", columnList = "user_id"))
public class SharedGroupMember {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "member_id")
    private Long memberId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "group_id", nullable = false)
    private SharedGroup group;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 15)
    private GroupRole role;

    @Column(name = "joined_at", nullable = false)
    private LocalDateTime joinedAt;

    public SharedGroupMember() {}

    @PrePersist
    void onCreate() {
        if (this.joinedAt == null) this.joinedAt = LocalDateTime.now();
    }

    public Long getMemberId() { return memberId; }
    public void setMemberId(Long memberId) { this.memberId = memberId; }

    public SharedGroup getGroup() { return group; }
    public void setGroup(SharedGroup group) { this.group = group; }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }

    public GroupRole getRole() { return role; }
    public void setRole(GroupRole role) { this.role = role; }

    public LocalDateTime getJoinedAt() { return joinedAt; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof SharedGroupMember other)) return false;
        return memberId != null && Objects.equals(memberId, other.memberId);
    }

    @Override
    public int hashCode() { return getClass().hashCode(); }

    public enum GroupRole {
        OWNER, EDITOR, VIEWER
    }
}
