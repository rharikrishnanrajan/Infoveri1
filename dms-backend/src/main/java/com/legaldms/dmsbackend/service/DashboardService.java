package com.legaldms.dmsbackend.service;

import com.legaldms.dmsbackend.domain.ApprovalStatus;
import com.legaldms.dmsbackend.domain.CaseFile;
import com.legaldms.dmsbackend.domain.CaseStatus;
import com.legaldms.dmsbackend.domain.ClassificationLevel;
import com.legaldms.dmsbackend.domain.Document;
import com.legaldms.dmsbackend.domain.UserRole;
import com.legaldms.dmsbackend.repository.ApprovalRepository;
import com.legaldms.dmsbackend.repository.CaseRepository;
import com.legaldms.dmsbackend.repository.DocumentRepository;
import com.legaldms.dmsbackend.repository.NotificationRepository;
import com.legaldms.dmsbackend.security.AuthUser;
import com.legaldms.dmsbackend.web.dto.AuditDtos;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DashboardService {

    private static final int RECENT_LIMIT = 10;

    private final AccessScopeService accessScopeService;
    private final CaseRepository caseRepository;
    private final DocumentRepository documentRepository;
    private final ApprovalRepository approvalRepository;
    private final NotificationRepository notificationRepository;
    private final DocumentMapper documentMapper;
    private final AuditQueryService auditQueryService;

    public DashboardService(AccessScopeService accessScopeService, CaseRepository caseRepository,
                            DocumentRepository documentRepository, ApprovalRepository approvalRepository,
                            NotificationRepository notificationRepository, DocumentMapper documentMapper,
                            AuditQueryService auditQueryService) {
        this.accessScopeService = accessScopeService;
        this.caseRepository = caseRepository;
        this.documentRepository = documentRepository;
        this.approvalRepository = approvalRepository;
        this.notificationRepository = notificationRepository;
        this.documentMapper = documentMapper;
        this.auditQueryService = auditQueryService;
    }

    @Transactional(readOnly = true)
    public AuditDtos.DashboardResponse dashboard(AuthUser actor) {
        AccessScopeService.AccessScope scope = accessScopeService.resolve(actor);
        long activeCases = caseRepository.findAll().stream()
                .filter(caseFile -> scope.accessibleCaseIds().contains(caseFile.getId()))
                .filter(caseFile -> caseFile.getStatus() != CaseStatus.CLOSED)
                .count();

        List<Document> recentDocs;
        long documentCount;
        if (scope.fullVisibility()) {
            documentCount = documentRepository.count();
            recentDocs = documentRepository.findAll(PageRequest.of(0, RECENT_LIMIT,
                    Sort.by(Sort.Direction.DESC, "updatedAt"))).getContent();
        } else {
            Map<UUID, Document> candidates = new LinkedHashMap<>();
            List<Document> allSharedDocs = scope.sharedDocumentIds().isEmpty() ? List.of()
                    : documentRepository.findAllById(scope.sharedDocumentIds());
            PageRequest recentPage = PageRequest.of(0, RECENT_LIMIT,
                    Sort.by(Sort.Direction.DESC, "updatedAt"));

            long countedDocuments = 0;
            if (!scope.fullAccessCaseIds().isEmpty()) {
                countedDocuments += documentRepository.countByCaseIdIn(scope.fullAccessCaseIds());
                documentRepository.findByCaseIdIn(scope.fullAccessCaseIds(), recentPage).getContent()
                        .forEach(doc -> candidates.put(doc.getId(), doc));
            }
            if (!scope.limitedCaseIds().isEmpty()) {
                countedDocuments += documentRepository.countByCaseIdInAndClassificationNot(
                        scope.limitedCaseIds(), ClassificationLevel.SECRET);
                documentRepository.findByCaseIdInAndClassificationNot(scope.limitedCaseIds(),
                                ClassificationLevel.SECRET, recentPage).getContent()
                        .forEach(doc -> candidates.put(doc.getId(), doc));
            }
            long extraShared = 0;
            for (Document document : allSharedDocs) {
                candidates.put(document.getId(), document);
                boolean countedInFullCase = scope.fullAccessCaseIds().contains(document.getCaseId());
                boolean countedInLimitedCase = scope.limitedCaseIds().contains(document.getCaseId())
                        && document.getClassification() != ClassificationLevel.SECRET;
                if (!countedInFullCase && !countedInLimitedCase) {
                    extraShared++;
                }
            }
            documentCount = countedDocuments + extraShared;
            recentDocs = candidates.values().stream()
                    .sorted(Comparator.comparing(Document::getUpdatedAt,
                            Comparator.nullsLast(Comparator.reverseOrder())))
                    .limit(RECENT_LIMIT)
                    .toList();
        }

        long pendingApprovals = approvalRepository.countByReviewerIdAndStatus(actor.id(), ApprovalStatus.PENDING);
        long unreadNotifications = notificationRepository.countByUserIdAndReadAtIsNull(actor.id());
        String integrityStatus = (actor.role() == UserRole.ADMIN || actor.role() == UserRole.AUDITOR)
                ? (auditQueryService.verifyChain(actor).isValid() ? "VALID" : "INVALID")
                : "UNKNOWN";
        List<com.legaldms.dmsbackend.web.dto.AuditDtos.AuditEntryResponse> recentActivity =
                new ArrayList<>(auditQueryService.recentForDashboard(actor, RECENT_LIMIT));
        return new AuditDtos.DashboardResponse(
                activeCases,
                documentCount,
                pendingApprovals,
                unreadNotifications,
                integrityStatus,
                documentMapper.toListItems(recentDocs),
                recentActivity);
    }
}
