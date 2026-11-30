package com.finverse.dto.ai;

import com.finverse.entity.AiLogAlert.LogType;
import java.time.LocalDateTime;

public record AiLogResponse(
        Long logId,
        LogType logType,
        String promptOrTrigger,
        String responseContent,
        LocalDateTime createdAt
) {}
