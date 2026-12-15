package com.legaldms.dmsbackend.web.dto;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class AuditDtos {

    private AuditDtos() {
    }

    public record AuditEntryResponse(
            Long id,
            Instant occurredAt,
            UUID userId,
            String userEmail,
            String action,
            String entityType,
            UUID entityId,
            UUID caseId,
            Map<String, Object> details,
            String ipAddress,
            String prevHash,
            String rowHash) {
    }

    public record AuditVerifyResponse(boolean isValid, Long firstBrokenId) {
    }

    public record DashboardResponse(
            long activeCases,
            long documents,
            long pendingApprovals,
            long unreadNotifications,
            String integrityStatus,
            List<DocumentDtos.DocumentListItemResponse> recentDocuments,
            List<AuditEntryResponse> recentActivity) {
    }
}
