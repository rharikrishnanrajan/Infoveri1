package com.legaldms.dmsbackend.web.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record LoginRequest(
            @JsonAlias({"email", "badgeId", "badge_id"})
            @NotBlank @Size(max = 320) String identifier,
            @NotBlank @Size(max = 200) String password) {
    }

    public record LoginResponse(String token, String tokenType, Instant expiresAt, UserDtos.UserResponse user) {
    }

    public record ForgotPasswordRequest(
            @NotBlank @Email @Size(max = 320) String email) {
    }

    public record ResetPasswordRequest(
            @NotBlank @Size(max = 512) String token,
            @NotBlank @Size(min = 8, max = 128) String newPassword) {
    }

    public record MessageResponse(String message) {
    }
}
