package com.legaldms.dmsbackend.web.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.legaldms.dmsbackend.domain.UserRole;
import com.legaldms.dmsbackend.domain.UserStatus;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public final class UserDtos {

    private UserDtos() {
    }

    public record UserResponse(
            UUID id,
            String email,
            String fullName,
            String badgeId,
            UserRole role,
            UUID departmentId,
            String departmentName,
            UserStatus status,
            boolean twoFactorEnabled,
            boolean hasSigningKey,
            String signingPublicKey,
            String keyFingerprint,
            Instant lastLoginAt,
            Instant createdAt,
            Instant updatedAt) {
    }

    public record InviteUserRequest(
            @NotBlank @Email @Size(max = 320) String email,
            @NotBlank @Size(max = 200) String fullName,
            @NotNull UserRole role,
            UUID departmentId,
            @Size(max = 50) String badgeId) {
    }

    public record UpdateUserRequest(
            @Size(max = 200) String fullName,
            UserRole role,
            UserStatus status,
            UUID departmentId,
            @Size(max = 50) String badgeId) {
    }

    public record UpdateProfileRequest(
            @Size(max = 200) String fullName,
            @Size(max = 50) String badgeId,
            UUID departmentId,
            String currentPassword,
            @Size(min = 8, max = 128) String newPassword) {
    }

    public record ChangePasswordRequest(
            @NotBlank @Size(max = 200) String currentPassword,
            @NotBlank @Size(min = 8, max = 128) String newPassword) {
    }

    public record SigningKeyRequest(
            @JsonAlias({"publicKeyPem", "publicKey"})
            @NotBlank @Size(max = 8192) String publicKey,
            @Size(max = 256) String keyFingerprint) {
    }

    public record UserLookupResponse(UUID id, String fullName, UserRole role) {
    }

    public record CreateDepartmentRequest(@NotBlank @Size(max = 200) String name) {
    }

    public record DepartmentResponse(UUID id, String name, Instant createdAt) {
    }
}
