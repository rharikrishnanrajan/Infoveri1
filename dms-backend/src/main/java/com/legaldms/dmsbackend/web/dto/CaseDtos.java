package com.legaldms.dmsbackend.web.dto;

import com.legaldms.dmsbackend.domain.AccessLevel;
import com.legaldms.dmsbackend.domain.CaseStatus;
import com.legaldms.dmsbackend.domain.ClassificationLevel;
import com.legaldms.dmsbackend.domain.UserRole;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public final class CaseDtos {

    private CaseDtos() {
    }

    public record CreateCaseRequest(
            @NotBlank @Size(max = 100) String caseNumber,
            @NotBlank @Size(max = 300) String title,
            @Size(max = 5000) String description,
            @NotNull ClassificationLevel classification,
            @NotNull UUID leadOfficerId,
            CaseStatus status) {
    }

    public record UpdateCaseRequest(
            @Size(max = 300) String title,
            @Size(max = 5000) String description,
            ClassificationLevel classification,
            CaseStatus status,
            UUID leadOfficerId) {
    }

    public record ChangeCaseStatusRequest(@NotNull CaseStatus status) {
    }

    public record AddMemberRequest(@NotNull UUID userId, @NotNull AccessLevel access) {
    }

    public record UpdateMemberAccessRequest(@NotNull AccessLevel access) {
    }

    public record CaseResponse(
            UUID id,
            String caseNumber,
            String title,
            String description,
            ClassificationLevel classification,
            CaseStatus status,
            UUID leadOfficerId,
            String leadOfficerName,
            UUID createdBy,
            String createdByName,
            Instant createdAt,
            Instant updatedAt,
            Instant closedAt,
            AccessLevel myAccess,
            long memberCount,
            long documentCount) {
    }

    public record CaseMemberResponse(
            UUID caseId,
            UUID userId,
            String userEmail,
            String userFullName,
            UserRole userRole,
            AccessLevel access,
            UUID addedBy,
            Instant addedAt) {
    }
}
