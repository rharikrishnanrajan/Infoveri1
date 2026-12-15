package com.legaldms.dmsbackend.service;

import com.legaldms.dmsbackend.audit.AuditService;
import com.legaldms.dmsbackend.domain.AccessLevel;
import com.legaldms.dmsbackend.domain.CaseFile;
import com.legaldms.dmsbackend.domain.CaseMember;
import com.legaldms.dmsbackend.domain.Document;
import com.legaldms.dmsbackend.domain.DocumentShare;
import com.legaldms.dmsbackend.repository.CaseMemberRepository;
import com.legaldms.dmsbackend.repository.CaseRepository;
import com.legaldms.dmsbackend.repository.DocumentRepository;
import com.legaldms.dmsbackend.repository.DocumentShareRepository;
import com.legaldms.dmsbackend.security.AccessPolicy;
import com.legaldms.dmsbackend.security.AuthUser;
import com.legaldms.dmsbackend.web.ApiException;
import java.time.Instant;
import java.util.UUID;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

/**
 * Loads documents together with the caller's membership and active share
 * access, enforcing the document, classification and share rules.
 */
@Service
public class DocumentAccessService {

    public record DocumentContext(Document document, CaseFile caseFile, AccessLevel membershipAccess,
                                  AccessLevel shareAccess) {
    }

    private final DocumentRepository documentRepository;
    private final CaseRepository caseRepository;
    private final CaseMemberRepository caseMemberRepository;
    private final DocumentShareRepository documentShareRepository;
    private final AccessPolicy accessPolicy;
    private final AuditService auditService;

    public DocumentAccessService(DocumentRepository documentRepository, CaseRepository caseRepository,
                                 CaseMemberRepository caseMemberRepository,
                                 DocumentShareRepository documentShareRepository,
                                 AccessPolicy accessPolicy, AuditService auditService) {
        this.documentRepository = documentRepository;
        this.caseRepository = caseRepository;
        this.caseMemberRepository = caseMemberRepository;
        this.documentShareRepository = documentShareRepository;
        this.accessPolicy = accessPolicy;
        this.auditService = auditService;
    }

    public DocumentContext loadReadable(AuthUser actor, UUID documentId) {
        DocumentContext context = load(actor, documentId);
        if (!accessPolicy.canReadDocument(actor, context.caseFile().getLeadOfficerId(),
                context.membershipAccess(), context.document().getClassification(), context.shareAccess())) {
            deny(actor, context, "READ_DOCUMENT");
        }
        return context;
    }

    public DocumentContext loadCommentable(AuthUser actor, UUID documentId) {
        DocumentContext context = load(actor, documentId);
        if (!accessPolicy.canCommentOnDocument(actor, context.caseFile().getLeadOfficerId(),
                context.membershipAccess(), context.document().getClassification(), context.shareAccess())) {
            deny(actor, context, "COMMENT_DOCUMENT");
        }
        return context;
    }

    public DocumentContext loadUploadable(AuthUser actor, UUID documentId) {
        DocumentContext context = load(actor, documentId);
        if (!accessPolicy.canUploadVersion(actor, context.caseFile().getLeadOfficerId(),
                context.membershipAccess(), context.document().getClassification())) {
            deny(actor, context, "UPLOAD_VERSION");
        }
        return context;
    }

    public DocumentContext loadSignable(AuthUser actor, UUID documentId) {
        DocumentContext context = load(actor, documentId);
        if (!accessPolicy.canSignVersion(actor, context.caseFile().getLeadOfficerId(),
                context.membershipAccess(), context.document().getClassification())) {
            deny(actor, context, "SIGN_VERSION");
        }
        return context;
    }

    public DocumentContext loadForShareRevocation(AuthUser actor, UUID documentId, UUID sharedBy) {
        DocumentContext context = load(actor, documentId);
        if (!accessPolicy.canRevokeShare(actor, sharedBy, context.caseFile().getLeadOfficerId(),
                context.membershipAccess())) {
            deny(actor, context, "REVOKE_SHARE");
        }
        return context;
    }

    public DocumentContext loadEditable(AuthUser actor, UUID documentId) {
        return loadEditable(actor, documentId, "EDIT_DOCUMENT");
    }

    public DocumentContext loadEditable(AuthUser actor, UUID documentId, String attemptedAction) {
        DocumentContext context = load(actor, documentId);
        if (!accessPolicy.canEditDocument(actor, context.caseFile().getLeadOfficerId(), context.membershipAccess())) {
            deny(actor, context, attemptedAction);
        }
        return context;
    }

    private DocumentContext load(AuthUser actor, UUID documentId) {
        Document document = documentRepository.findById(documentId)
                .orElseThrow(() -> ApiException.notFound("Document not found"));
        CaseFile caseFile = caseRepository.findById(document.getCaseId())
                .orElseThrow(() -> ApiException.notFound("Case not found"));
        if (actor == null) {
            auditService.logDeniedAccess(null, caseFile.getId(), document.getId(), "READ_DOCUMENT");
            throw new AccessDeniedException("You do not have permission to access this resource");
        }
        AccessLevel membership = caseMemberRepository.findByCaseIdAndUserId(caseFile.getId(), actor.id())
                .map(CaseMember::getAccess)
                .orElse(null);
        AccessLevel shareAccess = accessPolicy.highestShareAccess(
                documentShareRepository.findActiveShares(document.getId(), actor.id(), Instant.now()).stream()
                        .map(DocumentShare::getAccess)
                        .toList());
        return new DocumentContext(document, caseFile, membership, shareAccess);
    }

    private void deny(AuthUser actor, DocumentContext context, String attemptedAction) {
        auditService.logDeniedAccess(actor, context.caseFile().getId(), context.document().getId(), attemptedAction);
        throw new AccessDeniedException("You do not have permission to perform this action on this document");
    }
}
