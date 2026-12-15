package com.legaldms.dmsbackend.security;

import com.legaldms.dmsbackend.domain.UserRole;
import java.time.Instant;
import java.util.UUID;

public record JwtClaims(UUID userId, UserRole role, Instant expiresAt) {
}
