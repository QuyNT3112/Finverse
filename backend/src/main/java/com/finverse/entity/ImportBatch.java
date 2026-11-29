package com.finverse.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.Objects;

/**
 * ImportBatch entity – tracks each file upload job and its processing status.
 */
@Entity
@Table(name = "import_batches")
public class ImportBatch {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "batch_id")
    private Long batchId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "file_name", nullable = false, length = 255)
    private String fileName;

    @Enumerated(EnumType.STRING)
    @Column(name = "file_type", nullable = false, length = 10)
    private FileType fileType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private BatchStatus status;

    @Column(name = "uploaded_at", nullable = false, updatable = false)
    private Instant uploadedAt;

    @Column(name = "error_message", length = 1000)
    private String errorMessage;

    public ImportBatch() {}

    public ImportBatch(User user, String fileName, FileType fileType) {
        this.user = user;
        this.fileName = fileName;
        this.fileType = fileType;
        this.status = BatchStatus.PROCESSING;
    }

    @PrePersist
    void onCreate() {
        this.uploadedAt = Instant.now();
    }

    // ── Getters & Setters ──────────────────────────────────────────────

    public Long getBatchId() { return batchId; }
    public void setBatchId(Long batchId) { this.batchId = batchId; }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }

    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }

    public FileType getFileType() { return fileType; }
    public void setFileType(FileType fileType) { this.fileType = fileType; }

    public BatchStatus getStatus() { return status; }
    public void setStatus(BatchStatus status) { this.status = status; }

    public Instant getUploadedAt() { return uploadedAt; }

    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ImportBatch other)) return false;
        return batchId != null && Objects.equals(batchId, other.batchId);
    }

    @Override
    public int hashCode() { return getClass().hashCode(); }

    // ── Enums ──────────────────────────────────────────────────────────

    public enum FileType { CSV, XLSX, IMAGE, PDF }

    public enum BatchStatus { PROCESSING, PENDING_REVIEW, COMPLETED, FAILED }
}
