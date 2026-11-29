package com.finverse.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * AiLogAlert entity – persists all AI chat interactions and threshold alerts.
 * Ensures full auditability and conversation history.
 */
@Entity
@Table(name = "ai_logs_alerts",
       indexes = @Index(name = "idx_ai_log_user_created", columnList = "user_id, created_at"))
public class AiLogAlert {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "log_id")
    private Long logId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(name = "log_type", nullable = false, length = 10)
    private LogType logType;

    @Column(name = "prompt_or_trigger", nullable = false, columnDefinition = "TEXT")
    private String promptOrTrigger;

    @Column(name = "response_content", columnDefinition = "TEXT")
    private String responseContent;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    public AiLogAlert() {}

    public AiLogAlert(User user, LogType logType, String promptOrTrigger, String responseContent) {
        this.user = user;
        this.logType = logType;
        this.promptOrTrigger = promptOrTrigger;
        this.responseContent = responseContent;
        this.createdAt = LocalDateTime.now();
    }

    @PrePersist
    void onCreate() {
        if (this.createdAt == null) this.createdAt = LocalDateTime.now();
    }

    // ── Getters & Setters ──────────────────────────────────────────────

    public Long getLogId() { return logId; }
    public void setLogId(Long logId) { this.logId = logId; }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }

    public LogType getLogType() { return logType; }
    public void setLogType(LogType logType) { this.logType = logType; }

    public String getPromptOrTrigger() { return promptOrTrigger; }
    public void setPromptOrTrigger(String promptOrTrigger) { this.promptOrTrigger = promptOrTrigger; }

    public String getResponseContent() { return responseContent; }
    public void setResponseContent(String responseContent) { this.responseContent = responseContent; }

    public LocalDateTime getCreatedAt() { return createdAt; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof AiLogAlert other)) return false;
        return logId != null && Objects.equals(logId, other.logId);
    }

    @Override
    public int hashCode() { return getClass().hashCode(); }

    // ── Enum ───────────────────────────────────────────────────────────

    public enum LogType { CHAT, ALERT }
}
