package com.finverse.dto.budget;

import com.finverse.entity.AiLogAlert.LogType;
import java.time.LocalDateTime;

public record AlertLogResponse(
        Long logId,
        LogType logType,
        String promptOrTrigger,
        String responseContent,
        LocalDateTime createdAt
) {}
