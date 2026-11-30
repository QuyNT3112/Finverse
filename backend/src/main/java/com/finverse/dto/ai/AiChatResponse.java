package com.finverse.dto.ai;

import java.time.LocalDateTime;

public record AiChatResponse(
        Long logId,
        String periodMonth,
        String question,
        String answer,
        boolean dataAvailable,
        boolean usedGemini,
        LocalDateTime createdAt
) {}
