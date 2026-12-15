package com.legaldms.dmsbackend.service;

import com.legaldms.dmsbackend.audit.AuditService;
import com.legaldms.dmsbackend.domain.AccessLevel;
import com.legaldms.dmsbackend.domain.CaseFile;
import com.legaldms.dmsbackend.domain.CaseMember;
import com.legaldms.dmsbackend.repository.CaseMemberRepository;
import com.legaldms.dmsbackend.repository.CaseRepository;
import com.legaldms.dmsbackend.security.AccessPolicy;
import com.legaldms.dmsbackend.security.AuthUser;
import com.legaldms.dmsbackend.web.ApiException;
import java.util.UUID;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

/**
 * Loads cases and enforces case-level access through {@link AccessPolicy}.
 * Every denial is written to the audit trail before an AccessDeniedException
 * is thrown so the global handler can return a 403.
 */
@Service
public class CaseAccessService {

    public record CaseContext(CaseFile caseFile, AccessLevel membershipAccess) {
    }

    private final CaseRepository caseRepository;
    private final CaseMemberRepository caseMemberRepository;
    private final AccessPolicy accessPolicy;
    private final AuditService auditService;

    public CaseAccessService(CaseRepository caseRepository, CaseMemberRepository caseMemberRepository,
                             AccessPolicy accessPolicy, AuditService auditService) {
        this.caseRepository = caseRepository;
        this.caseMemberRepository = caseMemberRepository;
        this.accessPolicy = accessPolicy;
        this.auditService = auditService;
    }

    public CaseContext loadCase(UUID caseId) {
        CaseFile caseFile = caseRepository.findById(caseId)
                .orElseThrow(() -> ApiException.notFound("Case not found"));
        return new CaseContext(caseFile, null);
    }

    public CaseContext requireAccess(AuthUser actor, UUID caseId) {
        return requireAccess(actor, caseId, AccessLevel.VIEW, "VIEW_CASE");
    }

    public CaseContext requireAccess(AuthUser actor, UUID caseId, AccessLevel required, String attemptedAction) {
        CaseFile caseFile = caseRepository.findById(caseId)
                .orElseThrow(() -> ApiException.notFound("Case not found"));
        if (actor == null) {
            deny(null, caseId, null, attemptedAction);
        }
        AccessLevel membership = caseMemberRepository.findByCaseIdAndUserId(caseId, actor.id())
                .map(CaseMember::getAccess)
                .orElse(null);
        if (!accessPolicy.hasCaseAccess(actor, caseFile.getLeadOfficerId(), membership, required)) {
            deny(actor, caseId, null, attemptedAction);
        }
        return new CaseContext(caseFile, membership);
    }

    public void deny(AuthUser actor, UUID caseId, UUID documentId, String attemptedAction) {
        auditService.logDeniedAccess(actor, caseId, documentId, attemptedAction);
        throw new AccessDeniedException("You do not have permission to access this resource");
    }
}
