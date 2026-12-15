package com.legaldms.dmsbackend.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.legaldms.dmsbackend.config.JwtProperties;
import com.legaldms.dmsbackend.domain.UserRole;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.Test;

class JwtServiceTest {

    private static final String SECRET = Base64.getEncoder().encodeToString(
            "0123456789abcdef0123456789abcdef".getBytes(java.nio.charset.StandardCharsets.UTF_8));

    private static JwtService service(String secret, long expiryMinutes) {
        return new JwtService(new JwtProperties(secret, expiryMinutes));
    }

    @Test
    void generatesAndValidatesTokenWithUserIdRoleAndExpiry() {
        JwtService jwtService = service(SECRET, 60);
        UUID userId = UUID.randomUUID();
        Instant before = Instant.now();
        String token = jwtService.generateToken(userId, UserRole.PROSECUTOR);
        Instant after = Instant.now();

        JwtClaims claims = jwtService.parseToken(token);
        assertEquals(userId, claims.userId());
        assertEquals(UserRole.PROSECUTOR, claims.role());
        // JWT "exp" has second precision, so allow for truncation of the issue instant.
        assertFalse(claims.expiresAt().isBefore(before.plusSeconds(60 * 60).minusSeconds(1)));
        assertFalse(claims.expiresAt().isAfter(after.plusSeconds(60 * 60).plusSeconds(2)));
        assertEquals(60, jwtService.getExpiry().toMinutes());
    }

    @Test
    void rejectsTamperedToken() {
        JwtService jwtService = service(SECRET, 60);
        String token = jwtService.generateToken(UUID.randomUUID(), UserRole.ADMIN);
        String[] parts = token.split("\\.");
        // Flip a character at the start of the signature so real signature bytes change
        // (changing only the final base64url character may touch unused padding bits).
        char first = parts[2].charAt(0);
        char replacement = first == 'A' ? 'B' : 'A';
        String tampered = parts[0] + "." + parts[1] + "." + replacement + parts[2].substring(1);
        assertThrows(TokenValidationException.class, () -> jwtService.parseToken(tampered));
        // Tampering with the payload (role claim) must also invalidate the signature.
        String payloadTampered = parts[0] + "." + parts[1].substring(0, parts[1].length() - 2)
                + (parts[1].endsWith("AA") ? "BB" : "AA") + "." + parts[2];
        assertThrows(TokenValidationException.class, () -> jwtService.parseToken(payloadTampered));
    }

    @Test
    void rejectsTokenSignedWithDifferentKey() {
        JwtService issuer = service(Base64.getEncoder().encodeToString(
                "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa".getBytes(java.nio.charset.StandardCharsets.UTF_8)), 60);
        JwtService verifier = service(SECRET, 60);
        String token = issuer.generateToken(UUID.randomUUID(), UserRole.ADMIN);
        assertThrows(TokenValidationException.class, () -> verifier.parseToken(token));
    }

    @Test
    void rejectsExpiredToken() {
        JwtService jwtService = service(SECRET, 60);
        SecretKey key = Keys.hmacShaKeyFor(Base64.getDecoder().decode(SECRET));
        Instant now = Instant.now();
        String expired = Jwts.builder()
                .subject(UUID.randomUUID().toString())
                .claim("role", UserRole.ADMIN.name())
                .issuedAt(Date.from(now.minusSeconds(120)))
                .expiration(Date.from(now.minusSeconds(1)))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
        TokenValidationException ex = assertThrows(TokenValidationException.class,
                () -> jwtService.parseToken(expired));
        assertEquals("Invalid or expired token", ex.getMessage());
    }

    @Test
    void rejectsMissingOrMalformedTokens() {
        JwtService jwtService = service(SECRET, 60);
        assertThrows(TokenValidationException.class, () -> jwtService.parseToken(null));
        assertThrows(TokenValidationException.class, () -> jwtService.parseToken(""));
        assertThrows(TokenValidationException.class, () -> jwtService.parseToken("not-a-jwt"));
        assertThrows(TokenValidationException.class, () -> jwtService.parseToken("a.b.c"));
    }

    @Test
    void failsFastForMissingWeakOrMalformedSecret() {
        assertThrows(IllegalStateException.class, () -> new JwtService(new JwtProperties(null, 60)));
        assertThrows(IllegalStateException.class, () -> new JwtService(new JwtProperties("   ", 60)));
        assertThrows(IllegalStateException.class, () -> new JwtService(new JwtProperties("not base64!!!", 60)));
        String shortSecret = Base64.getEncoder().encodeToString("too-short".getBytes());
        assertThrows(IllegalStateException.class, () -> new JwtService(new JwtProperties(shortSecret, 60)));
        assertThrows(IllegalStateException.class, () -> new JwtService(new JwtProperties(SECRET, 0)));
    }

    @Test
    void generatedTokenIsValidJwtWithHs256() {
        JwtService jwtService = service(SECRET, 5);
        String token = jwtService.generateToken(UUID.randomUUID(), UserRole.AUDITOR);
        assertEquals(3, token.split("\\.").length);
        assertTrue(token.startsWith("eyJ"));
    }
}
