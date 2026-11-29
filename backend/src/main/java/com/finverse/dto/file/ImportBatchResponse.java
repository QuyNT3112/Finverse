package com.finverse.dto.file;

import com.finverse.dto.transaction.TransactionResponse;
import com.finverse.entity.ImportBatch.BatchStatus;
import com.finverse.entity.ImportBatch.FileType;

import java.time.Instant;
import java.util.List;

public record ImportBatchResponse(
    Long batchId,
    String fileName,
    FileType fileType,
    BatchStatus status,
    Instant uploadedAt,
    String errorMessage,
    int totalDrafts,
    int duplicateCount,
    int lowConfidenceCount,
    List<TransactionResponse> transactions
) {}
