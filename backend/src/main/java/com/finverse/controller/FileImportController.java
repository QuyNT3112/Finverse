package com.finverse.controller;

import com.finverse.dto.file.ColumnMapping;
import com.finverse.dto.file.ConfirmBatchRequest;
import com.finverse.dto.file.ImportBatchResponse;
import com.finverse.dto.transaction.TransactionResponse;
import com.finverse.security.FinverseUserPrincipal;
import com.finverse.service.FileImportService;
import com.finverse.service.FileParserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/finverse/files")
public class FileImportController {

    private final FileImportService fileImportService;
    private final FileParserService fileParserService;

    public FileImportController(FileImportService fileImportService, FileParserService fileParserService) {
        this.fileImportService = fileImportService;
        this.fileParserService = fileParserService;
    }

    /**
     * GET /api/finverse/files/template
     * Public endpoint: download sample CSV template (template_finverse.csv).
     */
    @GetMapping("/template")
    public ResponseEntity<byte[]> downloadTemplate() {
        byte[] csvBytes = fileParserService.generateCsvTemplate();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"template_finverse.csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csvBytes);
    }

    /**
     * POST /api/finverse/files/upload
     * Upload CSV, XLSX, JPG/PNG, or PDF and create DRAFT transactions.
     */
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ImportBatchResponse> upload(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @RequestParam("file") MultipartFile file,
            @RequestParam(required = false) String dateColumn,
            @RequestParam(required = false) String amountColumn,
            @RequestParam(required = false) String noteColumn,
            @RequestParam(required = false) String typeColumn
    ) {
        ColumnMapping mapping = new ColumnMapping(dateColumn, amountColumn, noteColumn, typeColumn);
        ImportBatchResponse response = fileImportService.uploadAndParse(
                principal.getUserId(), file, mapping.isEmpty() ? null : mapping);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * GET /api/finverse/files/batches
     * List all import batches for the current user.
     */
    @GetMapping("/batches")
    public ResponseEntity<List<ImportBatchResponse>> listBatches(
            @AuthenticationPrincipal FinverseUserPrincipal principal
    ) {
        return ResponseEntity.ok(fileImportService.listBatches(principal.getUserId()));
    }

    /**
     * GET /api/finverse/files/batches/{batchId}/drafts
     * Get all remaining DRAFT transactions for a specific batch.
     */
    @GetMapping("/batches/{batchId}/drafts")
    public ResponseEntity<ImportBatchResponse> getBatchDrafts(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @PathVariable Long batchId
    ) {
        return ResponseEntity.ok(fileImportService.getBatchDrafts(principal.getUserId(), batchId));
    }

    /**
     * POST /api/finverse/files/batches/{batchId}/confirm
     * Confirm (KEEP) or DISCARD draft transactions in a batch.
     */
    @PostMapping("/batches/{batchId}/confirm")
    public ResponseEntity<List<TransactionResponse>> confirmBatch(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @PathVariable Long batchId,
            @Valid @RequestBody ConfirmBatchRequest request
    ) {
        return ResponseEntity.ok(fileImportService.confirmBatch(principal.getUserId(), batchId, request));
    }

    /**
     * DELETE /api/finverse/files/batches/{batchId}
     * Discard all remaining DRAFT transactions in a batch.
     */
    @DeleteMapping("/batches/{batchId}")
    public ResponseEntity<Map<String, String>> discardBatch(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @PathVariable Long batchId
    ) {
        fileImportService.discardBatch(principal.getUserId(), batchId);
        return ResponseEntity.ok(Map.of("message", "Đã hủy bỏ lô giao dịch nháp"));
    }
}
