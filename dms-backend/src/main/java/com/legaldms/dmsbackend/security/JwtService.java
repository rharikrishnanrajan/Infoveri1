package com.legaldms.dmsbackend.security;

import com.legaldms.dmsbackend.config.JwtProperties;
import com.legaldms.dmsbackend.domain.UserRole;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Service;

/**
 * Creates and validates stateless HS256 JWTs. The secret must be provided as
 * base64 in {@code app.jwt.secret} and decode to at least 32 bytes.
 */
@Service
public class JwtService {

    private static final int MIN_KEY_BYTES = 32;

    private final SecretKey key;
    private final Duration expiry;

    public JwtService(JwtProperties properties) {
        if (properties.secret() == null || properties.secret().isBlank()) {
            throw new IllegalStateException("JWT_SECRET (app.jwt.secret) must be configured");
        }
        byte[] keyBytes;
        try {
            keyBytes = Base64.getDecoder().decode(properties.secret().trim());
        } catch (IllegalArgumentException ex) {
            // Do not include the secret value in the error.
            throw new IllegalStateException("JWT_SECRET (app.jwt.secret) must be valid base64", ex);
        }
        if (keyBytes.length < MIN_KEY_BYTES) {
            throw new IllegalStateException("JWT_SECRET (app.jwt.secret) must decode to at least 32 bytes");
        }
        if (properties.expiryMinutes() <= 0) {
            throw new IllegalStateException("app.jwt.expiry-minutes must be positive");
        }
        this.key = Keys.hmacShaKeyFor(keyBytes);
        this.expiry = Duration.ofMinutes(properties.expiryMinutes());
    }

    public String generateToken(UUID userId, UserRole role) {
        Instant now = Instant.now();
        Instant expiresAt = now.plus(expiry);
        return Jwts.builder()
                .subject(userId.toString())
                .claim("role", role.name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiresAt))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    public JwtClaims parseToken(String token) {
        if (token == null || token.isBlank()) {
            throw new TokenValidationException("Missing token");
        }
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            String subject = claims.getSubject();
            String role = claims.get("role", String.class);
            Date expiration = claims.getExpiration();
            if (subject == null || role == null || expiration == null) {
                throw new TokenValidationException("Token is missing required claims");
            }
            return new JwtClaims(UUID.fromString(subject), UserRole.valueOf(role), expiration.toInstant());
        } catch (JwtException | IllegalArgumentException ex) {
            throw new TokenValidationException("Invalid or expired token", ex);
        }
    }

    public Duration getExpiry() {
        return expiry;
    }
}
