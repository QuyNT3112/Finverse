package com.finverse.controller;

import com.finverse.dto.transaction.*;
import com.finverse.entity.Transaction.TransactionStatus;
import com.finverse.entity.TransactionType;
import com.finverse.security.FinverseUserPrincipal;
import com.finverse.service.TransactionService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.Map;

@RestController
@RequestMapping("/api/finverse/transactions")
public class TransactionController {

    private final TransactionService transactionService;

    public TransactionController(TransactionService transactionService) {
        this.transactionService = transactionService;
    }

    /**
     * GET /api/finverse/transactions
     * Paginated, filterable transaction list (user-scoped).
     */
    @GetMapping
    public ResponseEntity<Page<TransactionResponse>> list(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @RequestParam(required = false) TransactionStatus status,
            @RequestParam(required = false) TransactionType type,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Long tagId,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(transactionService.list(
                principal.getUserId(), status, type, categoryId, tagId, keyword, from, to, page, size));
    }

    /**
     * GET /api/finverse/transactions/{id}
     * Returns a single transaction (user must own it).
     */
    @GetMapping("/{id}")
    public ResponseEntity<TransactionResponse> getById(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(transactionService.getById(principal.getUserId(), id));
    }

    /**
     * POST /api/finverse/transactions
     * Create a manual CONFIRMED transaction.
     */
    @PostMapping
    public ResponseEntity<TransactionResponse> create(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @Valid @RequestBody CreateTransactionRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(transactionService.create(principal.getUserId(), request));
    }

    /**
     * PUT /api/finverse/transactions/{id}
     * Update a transaction (user must own it).
     */
    @PutMapping("/{id}")
    public ResponseEntity<TransactionResponse> update(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody UpdateTransactionRequest request
    ) {
        return ResponseEntity.ok(transactionService.update(principal.getUserId(), id, request));
    }

    /**
     * DELETE /api/finverse/transactions/{id}
     * Delete a transaction (user must own it).
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, String>> delete(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @PathVariable Long id
    ) {
        transactionService.delete(principal.getUserId(), id);
        return ResponseEntity.ok(Map.of("message", "Giao dịch đã được xóa thành công"));
    }

    @PostMapping("/{id}/confirm")
    public ResponseEntity<TransactionResponse> confirmDraft(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(transactionService.confirmDraft(principal.getUserId(), id));
    }

    @PostMapping("/{id}/split")
    public ResponseEntity<java.util.List<TransactionResponse>> split(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody SplitTransactionRequest request
    ) {
        return ResponseEntity.ok(transactionService.splitTransaction(principal.getUserId(), id, request));
    }
}
