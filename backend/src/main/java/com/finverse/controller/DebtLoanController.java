package com.finverse.controller;

import com.finverse.dto.debt.*;
import com.finverse.security.FinverseUserPrincipal;
import com.finverse.service.DebtLoanService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/finverse/debts")
public class DebtLoanController {

    private final DebtLoanService debtService;

    public DebtLoanController(DebtLoanService debtService) {
        this.debtService = debtService;
    }

    @GetMapping
    public ResponseEntity<DebtLoanSummaryResponse> list(@AuthenticationPrincipal FinverseUserPrincipal principal) {
        return ResponseEntity.ok(debtService.list(principal.getUserId()));
    }

    @PostMapping
    public ResponseEntity<DebtLoanResponse> create(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @Valid @RequestBody CreateDebtLoanRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(debtService.create(principal.getUserId(), request));
    }

    @PostMapping("/{id}/pay")
    public ResponseEntity<DebtLoanResponse> pay(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody PayDebtLoanRequest request
    ) {
        return ResponseEntity.ok(debtService.pay(principal.getUserId(), id, request));
    }

    @PostMapping("/check-reminders")
    public ResponseEntity<Map<String, String>> triggerReminders() {
        debtService.sendDueDateReminders();
        return ResponseEntity.ok(Map.of("message", "Đã kiểm tra và gửi nhắc nhở các khoản đến hạn"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, String>> delete(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @PathVariable Long id
    ) {
        debtService.delete(principal.getUserId(), id);
        return ResponseEntity.ok(Map.of("message", "Đã xóa khoản nợ/cho vay"));
    }
}
