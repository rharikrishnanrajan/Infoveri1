package com.legaldms.dmsbackend.web.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.legaldms.dmsbackend.domain.ApprovalStatus;
import com.legaldms.dmsbackend.domain.ClassificationLevel;
import com.legaldms.dmsbackend.domain.DocumentType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class DocumentDtos {

    private DocumentDtos() {
    }

    /** JSON metadata part for POST /api/documents. */
    public record CreateDocumentMetadata(
            @NotNull UUID caseId,
            @NotNull DocumentType docType,
            @NotBlank @Size(max = 300) String title,
            @NotNull ClassificationLevel classification,
            @Size(max = 100) List<@Size(max = 100) String> tags,
            UUID retentionPolicyId) {
    }

    /** Form fields for multipart document creation; the file itself is a separate request part. */
    public record CreateDocumentForm(
            @NotBlank @Size(max = 300) String title,
            @NotNull DocumentType docType,
            @NotNull ClassificationLevel classification,
            @Size(max = 100) List<@Size(max = 100) String> tags,
            UUID retentionPolicyId) {
    }

    public record UpdateDocumentRequest(
            @Size(max = 300) String title,
            DocumentType docType,
            ClassificationLevel classification,
            @Size(max = 100) List<@Size(max = 100) String> tags,
            UUID retentionPolicyId) {
    }

    public record VersionResponse(
            UUID id,
            UUID documentId,
            int versionNo,
            String fileName,
            String mimeType,
            long sizeBytes,
            String sha256,
            String signature,
            UUID signedBy,
            String signedByName,
            Instant signedAt,
            UUID uploadedBy,
            String uploadedByName,
            Instant uploadedAt) {
    }

    public record DocumentListItemResponse(
            UUID id,
            UUID caseId,
            DocumentType docType,
            String title,
            ClassificationLevel classification,
            List<String> tags,
            ApprovalStatus approvalStatus,
            UUID currentVersionId,
            Integer currentVersionNo,
            String currentFileName,
            String currentMimeType,
            Long currentSizeBytes,
            String currentSha256,
            boolean underLegalHold,
            UUID activeLegalHoldId,
            UUID createdBy,
            String createdByName,
            Instant createdAt,
            Instant updatedAt) {
    }

    public record DocumentResponse(
            UUID id,
            UUID caseId,
            DocumentType docType,
            String title,
            ClassificationLevel classification,
            List<String> tags,
            ApprovalStatus approvalStatus,
            UUID retentionPolicyId,
            UUID currentVersionId,
            UUID createdBy,
            String createdByName,
            Instant createdAt,
            Instant updatedAt,
            VersionResponse currentVersion,
            List<VersionResponse> versions,
            CollaborationDtos.LegalHoldResponse activeLegalHold) {
    }

    public record VerifyIntegrityResponse(
            UUID documentId,
            UUID versionId,
            String expectedSha256,
            String actualSha256,
            boolean valid,
            Instant checkedAt) {
    }

    public record SignVersionRequest(
            @JsonAlias({"signatureBase64", "signature"})
            @NotBlank @Size(max = 16384) String signature,
            @Size(max = 50) String algorithm) {
    }
}
