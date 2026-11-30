package com.finverse.controller;

import com.finverse.dto.goal.*;
import com.finverse.security.FinverseUserPrincipal;
import com.finverse.service.SavingGoalService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/finverse/goals")
public class SavingGoalController {

    private final SavingGoalService goalService;

    public SavingGoalController(SavingGoalService goalService) {
        this.goalService = goalService;
    }

    @GetMapping
    public ResponseEntity<List<SavingGoalResponse>> list(
            @AuthenticationPrincipal FinverseUserPrincipal principal
    ) {
        return ResponseEntity.ok(goalService.list(principal.getUserId()));
    }

    @PostMapping
    public ResponseEntity<SavingGoalResponse> create(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @Valid @RequestBody CreateSavingGoalRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(goalService.create(principal.getUserId(), request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<SavingGoalResponse> update(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody UpdateSavingGoalRequest request
    ) {
        return ResponseEntity.ok(goalService.update(principal.getUserId(), id, request));
    }

    @PatchMapping("/{id}/deposit")
    public ResponseEntity<SavingGoalResponse> deposit(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody DepositGoalRequest request
    ) {
        return ResponseEntity.ok(goalService.deposit(principal.getUserId(), id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @PathVariable Long id
    ) {
        goalService.delete(principal.getUserId(), id);
        return ResponseEntity.noContent().build();
    }
}
