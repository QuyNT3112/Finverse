package com.finverse.controller;

import com.finverse.dto.transaction.TransactionResponse;
import com.finverse.dto.wallet.*;
import com.finverse.security.FinverseUserPrincipal;
import com.finverse.service.WalletService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/finverse/wallets")
public class WalletController {

    private final WalletService walletService;

    public WalletController(WalletService walletService) {
        this.walletService = walletService;
    }

    @GetMapping
    public ResponseEntity<WalletSummaryResponse> list(
            @AuthenticationPrincipal FinverseUserPrincipal principal
    ) {
        return ResponseEntity.ok(walletService.list(principal.getUserId()));
    }

    @PostMapping
    public ResponseEntity<WalletResponse> create(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @Valid @RequestBody CreateWalletRequest req
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(walletService.create(principal.getUserId(), req));
    }

    @PutMapping("/{id}")
    public ResponseEntity<WalletResponse> update(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody UpdateWalletRequest req
    ) {
        return ResponseEntity.ok(walletService.update(principal.getUserId(), id, req));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @PathVariable Long id
    ) {
        walletService.delete(principal.getUserId(), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/transfer")
    public ResponseEntity<TransactionResponse> transfer(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @Valid @RequestBody TransferRequest req
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(walletService.transfer(principal.getUserId(), req));
    }
}
