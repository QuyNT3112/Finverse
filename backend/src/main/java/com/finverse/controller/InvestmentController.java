package com.finverse.controller;

import com.finverse.dto.investment.*;
import com.finverse.security.FinverseUserPrincipal;
import com.finverse.service.InvestmentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/finverse/investments")
public class InvestmentController {

    private final InvestmentService investmentService;

    public InvestmentController(InvestmentService investmentService) {
        this.investmentService = investmentService;
    }

    @GetMapping
    public ResponseEntity<InvestmentSummaryResponse> summary(@AuthenticationPrincipal FinverseUserPrincipal principal) {
        return ResponseEntity.ok(investmentService.summary(principal.getUserId()));
    }

    @PostMapping
    public ResponseEntity<InvestmentResponse> create(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @Valid @RequestBody CreateInvestmentRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(investmentService.create(principal.getUserId(), request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<InvestmentResponse> update(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody UpdateInvestmentRequest request
    ) {
        return ResponseEntity.ok(investmentService.update(principal.getUserId(), id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, String>> delete(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @PathVariable Long id
    ) {
        investmentService.delete(principal.getUserId(), id);
        return ResponseEntity.ok(Map.of("message", "Đã xóa tài sản đầu tư"));
    }
}
