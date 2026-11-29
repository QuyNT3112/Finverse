package com.finverse.dto.auth;

import java.time.Instant;

public record AuthResponse(
    String accessToken,
    String tokenType,
    Long userId,
    String email,
    String fullName,
    Instant createdAt
) {}
