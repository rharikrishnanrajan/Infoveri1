package com.legaldms.dmsbackend.web.dto;

import com.legaldms.dmsbackend.domain.ApprovalStatus;
import com.legaldms.dmsbackend.domain.ClassificationLevel;
import com.legaldms.dmsbackend.domain.DocumentType;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class SearchDtos {

    private SearchDtos() {
    }

    public record SearchResultResponse(
            UUID documentId,
            UUID caseId,
            String caseNumber,
            String title,
            DocumentType docType,
            ClassificationLevel classification,
            List<String> tags,
            ApprovalStatus approvalStatus,
            UUID currentVersionId,
            Instant createdAt,
            Instant updatedAt,
            double rank,
            String snippet) {
    }
}
