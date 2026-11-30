package com.finverse.controller;

import com.finverse.dto.budget.*;
import com.finverse.security.FinverseUserPrincipal;
import com.finverse.service.BudgetService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/finverse/budgets")
public class BudgetController {

    private final BudgetService budgetService;

    public BudgetController(BudgetService budgetService) {
        this.budgetService = budgetService;
    }

    @GetMapping
    public ResponseEntity<List<BudgetResponse>> list(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @RequestParam(required = false) String month
    ) {
        return ResponseEntity.ok(budgetService.listByMonth(principal.getUserId(), month));
    }

    @PostMapping
    public ResponseEntity<BudgetResponse> create(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @Valid @RequestBody CreateBudgetRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(budgetService.create(principal.getUserId(), request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<BudgetResponse> update(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody UpdateBudgetRequest request
    ) {
        return ResponseEntity.ok(budgetService.update(principal.getUserId(), id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @PathVariable Long id
    ) {
        budgetService.delete(principal.getUserId(), id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/alerts")
    public ResponseEntity<List<AlertLogResponse>> listAlerts(
            @AuthenticationPrincipal FinverseUserPrincipal principal
    ) {
        return ResponseEntity.ok(budgetService.listAlerts(principal.getUserId()));
    }

    @PostMapping("/copy-previous")
    public ResponseEntity<List<BudgetResponse>> copyFromPrevious(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @RequestParam(required = false) String month
    ) {
        return ResponseEntity.ok(budgetService.copyFromPreviousMonth(principal.getUserId(), month));
    }
}
