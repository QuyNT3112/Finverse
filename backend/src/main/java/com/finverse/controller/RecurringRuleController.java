package com.finverse.controller;

import com.finverse.dto.recurring.CreateRecurringRuleRequest;
import com.finverse.dto.recurring.RecurringRuleResponse;
import com.finverse.dto.transaction.TransactionResponse;
import com.finverse.security.FinverseUserPrincipal;
import com.finverse.service.RecurringRuleService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/finverse/recurring")
public class RecurringRuleController {

    private final RecurringRuleService recurringService;

    public RecurringRuleController(RecurringRuleService recurringService) {
        this.recurringService = recurringService;
    }

    @GetMapping
    public ResponseEntity<List<RecurringRuleResponse>> list(
            @AuthenticationPrincipal FinverseUserPrincipal principal
    ) {
        return ResponseEntity.ok(recurringService.list(principal.getUserId()));
    }

    @PostMapping
    public ResponseEntity<RecurringRuleResponse> create(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @Valid @RequestBody CreateRecurringRuleRequest req
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(recurringService.create(principal.getUserId(), req));
    }

    @PatchMapping("/{id}/toggle")
    public ResponseEntity<RecurringRuleResponse> toggle(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(recurringService.toggleActive(principal.getUserId(), id));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @PathVariable Long id
    ) {
        recurringService.delete(principal.getUserId(), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/generate-due")
    public ResponseEntity<List<TransactionResponse>> generateDue(
            @AuthenticationPrincipal FinverseUserPrincipal principal
    ) {
        return ResponseEntity.ok(recurringService.generateDueDrafts(principal.getUserId()));
    }
}
