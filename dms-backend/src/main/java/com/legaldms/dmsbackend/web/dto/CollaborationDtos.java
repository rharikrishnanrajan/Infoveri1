package com.legaldms.dmsbackend.web.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.legaldms.dmsbackend.domain.AccessLevel;
import com.legaldms.dmsbackend.domain.ApprovalStatus;
import com.legaldms.dmsbackend.domain.DocumentType;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class CollaborationDtos {

    private CollaborationDtos() {
    }

    public record ShareRequest(
            @JsonAlias({"userId", "sharedWith"})
            @NotNull UUID sharedWith,
            @NotNull AccessLevel access,
            @Future Instant expiresAt) {
    }

    public record ShareResponse(
            UUID id,
            UUID documentId,
            UUID sharedWith,
            String sharedWithEmail,
            String sharedWithName,
            UUID sharedBy,
            String sharedByName,
            AccessLevel access,
            Instant expiresAt,
            Instant revokedAt,
            Instant createdAt) {
    }

    public record SharedWithMeResponse(
            UUID shareId,
            AccessLevel access,
            Instant expiresAt,
            Instant sharedAt,
            UUID sharedBy,
            String sharedByName,
            DocumentDtos.DocumentListItemResponse document) {
    }

    public record CommentRequest(@NotBlank @Size(max = 10000) String body) {
    }

    public record CommentResponse(
            UUID id,
            UUID documentId,
            UUID userId,
            String userEmail,
            String userFullName,
            String body,
            Instant createdAt) {
    }

    public record ApprovalRequestBody(UUID versionId, UUID reviewerId) {
    }

    public record ApprovalApproveRequest(@Size(max = 5000) String comment) {
    }

    public record ApprovalRejectRequest(@NotBlank @Size(max = 5000) String comment) {
    }

    public record ApprovalDecisionRequest(
            @NotNull ApprovalStatus decision,
            @Size(max = 5000) String comment) {
    }

    public record ApprovalResponse(
            UUID id,
            UUID documentId,
            String documentTitle,
            UUID versionId,
            UUID requestedBy,
            String requestedByName,
            UUID reviewerId,
            String reviewerName,
            ApprovalStatus status,
            String comment,
            Instant requestedAt,
            Instant decidedAt) {
    }

    public record LegalHoldRequest(@NotBlank @Size(max = 5000) String reason) {
    }

    public record LegalHoldResponse(
            UUID id,
            UUID documentId,
            String reason,
            UUID placedBy,
            String placedByName,
            Instant placedAt,
            UUID releasedBy,
            String releasedByName,
            Instant releasedAt,
            boolean active) {
    }

    public record RetentionPolicyRequest(
            @NotBlank @Size(max = 200) String name,
            @NotNull @Size(min = 1, max = 50) List<DocumentType> appliesTo,
            @PositiveOrZero Integer retentionYears,
            boolean keepUntilCaseClosed) {
    }

    public record RetentionPolicyResponse(
            UUID id,
            String name,
            List<DocumentType> appliesTo,
            Integer retentionYears,
            boolean keepUntilCaseClosed,
            Instant createdAt) {
    }

    public record RetentionPolicyAssignmentRequest(UUID policyId) {
    }

    public record NotificationResponse(
            UUID id,
            String type,
            String message,
            UUID documentId,
            Instant readAt,
            Instant createdAt) {
    }
}
