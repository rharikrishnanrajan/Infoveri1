package com.legaldms.dmsbackend.web.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class ReportDtos {

    private ReportDtos() {
    }

    public record ChainOfCustodyResponse(
            Instant generatedAt,
            UUID generatedBy,
            String generatedByEmail,
            UUID caseId,
            String caseNumber,
            String caseTitle,
            DocumentDtos.DocumentResponse document,
            List<CollaborationDtos.ShareResponse> shares,
            List<CollaborationDtos.CommentResponse> comments,
            List<CollaborationDtos.ApprovalResponse> approvals,
            List<CollaborationDtos.LegalHoldResponse> legalHolds,
            List<AuditDtos.AuditEntryResponse> auditTrail) {
    }
}
