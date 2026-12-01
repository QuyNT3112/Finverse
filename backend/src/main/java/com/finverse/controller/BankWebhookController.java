package com.finverse.controller;

import com.finverse.dto.transaction.TransactionResponse;
import com.finverse.dto.webhook.BankWebhookPayload;
import com.finverse.dto.webhook.CreateWebhookConfigRequest;
import com.finverse.dto.webhook.WebhookConfigResponse;
import com.finverse.security.FinverseUserPrincipal;
import com.finverse.service.BankWebhookService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/finverse/webhooks")
public class BankWebhookController {

    private final BankWebhookService webhookService;

    public BankWebhookController(BankWebhookService webhookService) {
        this.webhookService = webhookService;
    }

    /**
     * Public webhook endpoint for SePay, Casso, or Gmail/Apps Script email forwarders.
     * Authenticated via the per-config secret token in the path.
     */
    @PostMapping("/ingest/{secret}")
    public ResponseEntity<TransactionResponse> ingest(
            @PathVariable String secret,
            @RequestBody BankWebhookPayload payload
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(webhookService.ingestBySecret(secret, payload));
    }

    @GetMapping("/configs")
    public ResponseEntity<List<WebhookConfigResponse>> listConfigs(
            @AuthenticationPrincipal FinverseUserPrincipal principal
    ) {
        return ResponseEntity.ok(webhookService.listConfigs(principal.getUserId()));
    }

    @PostMapping("/configs")
    public ResponseEntity<WebhookConfigResponse> createConfig(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @Valid @RequestBody CreateWebhookConfigRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(webhookService.createConfig(principal.getUserId(), request));
    }

    @PatchMapping("/configs/{id}/toggle")
    public ResponseEntity<WebhookConfigResponse> toggleConfig(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(webhookService.toggleConfig(principal.getUserId(), id));
    }

    @PostMapping("/configs/{id}/simulate")
    public ResponseEntity<TransactionResponse> simulate(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @PathVariable Long id,
            @RequestBody BankWebhookPayload payload
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(webhookService.simulate(principal.getUserId(), id, payload));
    }

    @DeleteMapping("/configs/{id}")
    public ResponseEntity<Map<String, String>> deleteConfig(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @PathVariable Long id
    ) {
        webhookService.deleteConfig(principal.getUserId(), id);
        return ResponseEntity.ok(Map.of("message", "Đã xóa cấu hình webhook"));
    }
}
