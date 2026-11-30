package com.finverse.controller;

import com.finverse.dto.ai.AiChatRequest;
import com.finverse.dto.ai.AiChatResponse;
import com.finverse.dto.ai.AiLogResponse;
import com.finverse.entity.AiLogAlert.LogType;
import com.finverse.security.FinverseUserPrincipal;
import com.finverse.service.AiAssistantService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/finverse/ai")
public class AiAssistantController {

    private final AiAssistantService aiAssistantService;

    public AiAssistantController(AiAssistantService aiAssistantService) {
        this.aiAssistantService = aiAssistantService;
    }

    @PostMapping("/chat")
    public ResponseEntity<AiChatResponse> chat(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @Valid @RequestBody AiChatRequest req
    ) {
        return ResponseEntity.ok(aiAssistantService.chat(principal.getUserId(), req));
    }

    @GetMapping("/history")
    public ResponseEntity<List<AiLogResponse>> history(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @RequestParam(required = false) LogType type
    ) {
        return ResponseEntity.ok(aiAssistantService.getHistory(principal.getUserId(), type));
    }
}
