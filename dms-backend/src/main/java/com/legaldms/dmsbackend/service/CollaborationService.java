package com.legaldms.dmsbackend.service;

import com.legaldms.dmsbackend.audit.AuditActions;
import com.legaldms.dmsbackend.audit.AuditService;
import com.legaldms.dmsbackend.domain.AccessLevel;
import com.legaldms.dmsbackend.domain.Approval;
import com.legaldms.dmsbackend.domain.ApprovalStatus;
import com.legaldms.dmsbackend.domain.Document;
import com.legaldms.dmsbackend.domain.DocumentComment;
import com.legaldms.dmsbackend.domain.DocumentShare;
import com.legaldms.dmsbackend.domain.DocumentVersion;
import com.legaldms.dmsbackend.domain.LegalHold;
import com.legaldms.dmsbackend.domain.User;
import com.legaldms.dmsbackend.domain.UserStatus;
import com.legaldms.dmsbackend.repository.ApprovalRepository;
import com.legaldms.dmsbackend.repository.DocumentCommentRepository;
import com.legaldms.dmsbackend.repository.DocumentRepository;
import com.legaldms.dmsbackend.repository.DocumentShareRepository;
import com.legaldms.dmsbackend.repository.DocumentVersionRepository;
import com.legaldms.dmsbackend.repository.LegalHoldRepository;
import com.legaldms.dmsbackend.repository.UserRepository;
import com.legaldms.dmsbackend.security.AccessPolicy;
import com.legaldms.dmsbackend.security.AuthUser;
import com.legaldms.dmsbackend.web.ApiException;
import com.legaldms.dmsbackend.web.dto.CollaborationDtos;
import com.legaldms.dmsbackend.web.dto.DocumentDtos;
import com.legaldms.dmsbackend.web.dto.PageResponse;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CollaborationService {

    private final DocumentShareRepository shareRepository;
    private final DocumentCommentRepository commentRepository;
    private final ApprovalRepository approvalRepository;
    private final LegalHoldRepository legalHoldRepository;
    private final DocumentRepository documentRepository;
    private final DocumentVersionRepository versionRepository;
    private final UserRepository userRepository;
    private final DocumentAccessService documentAccessService;
    private final DocumentMapper documentMapper;
    private final AccessPolicy accessPolicy;
    private final AuditService auditService;
    private final NotificationService notificationService;

    public CollaborationService(DocumentShareRepository shareRepository, DocumentCommentRepository commentRepository,
                                ApprovalRepository approvalRepository, LegalHoldRepository legalHoldRepository,
                                DocumentRepository documentRepository, DocumentVersionRepository versionRepository,
                                UserRepository userRepository, DocumentAccessService documentAccessService,
                                DocumentMapper documentMapper, AccessPolicy accessPolicy, AuditService auditService,
                                NotificationService notificationService) {
        this.shareRepository = shareRepository;
        this.commentRepository = commentRepository;
        this.approvalRepository = approvalRepository;
        this.legalHoldRepository = legalHoldRepository;
        this.documentRepository = documentRepository;
        this.versionRepository = versionRepository;
        this.userRepository = userRepository;
        this.documentAccessService = documentAccessService;
        this.documentMapper = documentMapper;
        this.accessPolicy = accessPolicy;
        this.auditService = auditService;
        this.notificationService = notificationService;
    }

    // ---- Shares ---------------------------------------------------------

    @Transactional
    public CollaborationDtos.ShareResponse createShare(AuthUser actor, UUID documentId,
                                                       CollaborationDtos.ShareRequest request) {
        DocumentAccessService.DocumentContext context = documentAccessService.loadEditable(actor, documentId,
                "SHARE_DOCUMENT");
        if (request.access() != AccessLevel.VIEW && request.access() != AccessLevel.COMMENT) {
            throw ApiException.badRequest("Shares can only grant VIEW or COMMENT access");
        }
        if (actor.id().equals(request.sharedWith())) {
            throw ApiException.badRequest("You cannot share a document with yourself");
        }
        User target = userRepository.findById(request.sharedWith())
                .orElseThrow(() -> ApiException.badRequest("User not found"));
        if (target.getStatus() == UserStatus.DISABLED) {
            throw ApiException.badRequest("Cannot share a document with a disabled user");
        }
        Instant now = Instant.now();
        if (request.expiresAt() != null && !request.expiresAt().isAfter(now)) {
            throw ApiException.badRequest("Share expiry must be in the future");
        }
        DocumentShare share = new DocumentShare();
        share.setDocumentId(documentId);
        share.setSharedWith(target.getId());
        share.setSharedBy(actor.id());
        share.setAccess(request.access());
        share.setExpiresAt(request.expiresAt());
        share.setCreatedAt(now);
        share = shareRepository.saveAndFlush(share);

        Document document = context.document();
        notificationService.create(target.getId(), "DOCUMENT_SHARED",
                "A document has been shared with you", documentId);
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("shareId", share.getId());
        details.put("documentId", documentId);
        details.put("sharedWith", target.getId());
        details.put("access", share.getAccess().name());
        details.put("expiresAt", share.getExpiresAt());
        auditService.log(actor, AuditActions.DOCUMENT_SHARED, "document", documentId, document.getCaseId(), details);

        Map<UUID, User> users = documentMapper.loadUsers(List.of(target.getId(), actor.id()));
        users.put(actor.id(), actorAsUser(actor, users.get(actor.id())));
        return toShareResponse(share, users);
    }

    @Transactional(readOnly = true)
    public PageResponse<CollaborationDtos.SharedWithMeResponse> listSharedWithMe(AuthUser actor, int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        Pageable pageable = PageRequest.of(safePage, safeSize);
        Page<DocumentShare> shares = shareRepository.findActiveSharedWith(actor.id(), Instant.now(), pageable);
        Set<UUID> documentIds = new LinkedHashSet<>();
        Set<UUID> userIds = new LinkedHashSet<>();
        for (DocumentShare share : shares.getContent()) {
            documentIds.add(share.getDocumentId());
            userIds.add(share.getSharedBy());
        }
        Map<UUID, Document> documents = new HashMap<>();
        if (!documentIds.isEmpty()) {
            documentRepository.findAllById(documentIds).forEach(doc -> documents.put(doc.getId(), doc));
        }
        List<Document> orderedDocs = new ArrayList<>();
        for (UUID documentId : documentIds) {
            Document document = documents.get(documentId);
            if (document != null) {
                orderedDocs.add(document);
            }
        }
        Map<UUID, DocumentDtos.DocumentListItemResponse> items = new HashMap<>();
        List<DocumentDtos.DocumentListItemResponse> itemList = documentMapper.toListItems(orderedDocs);
        for (int i = 0; i < orderedDocs.size(); i++) {
            items.put(orderedDocs.get(i).getId(), itemList.get(i));
        }
        Map<UUID, User> users = documentMapper.loadUsers(userIds);
        return PageResponse.from(shares, share -> new CollaborationDtos.SharedWithMeResponse(
                share.getId(),
                share.getAccess(),
                share.getExpiresAt(),
                share.getCreatedAt(),
                share.getSharedBy(),
                displayName(users.get(share.getSharedBy())),
                items.get(share.getDocumentId())));
    }

    @Transactional(readOnly = true)
    public List<CollaborationDtos.ShareResponse> listDocumentShares(AuthUser actor, UUID documentId) {
        documentAccessService.loadEditable(actor, documentId);
        return sharesForReport(documentId);
    }

    @Transactional
    public CollaborationDtos.ShareResponse revokeShare(AuthUser actor, UUID shareId) {
        DocumentShare share = shareRepository.findById(shareId)
                .orElseThrow(() -> ApiException.notFound("Share not found"));
        DocumentAccessService.DocumentContext context = documentAccessService.loadForShareRevocation(actor,
                share.getDocumentId(), share.getSharedBy());
        if (share.getRevokedAt() != null) {
            Map<UUID, User> users = documentMapper.loadUsers(List.of(share.getSharedWith(), share.getSharedBy()));
            return toShareResponse(share, users);
        }
        share.setRevokedAt(Instant.now());
        share = shareRepository.saveAndFlush(share);
        Document document = context.document();
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("shareId", share.getId());
        details.put("documentId", share.getDocumentId());
        details.put("sharedWith", share.getSharedWith());
        auditService.log(actor, AuditActions.SHARE_REVOKED, "document", share.getDocumentId(), document.getCaseId(),
                details);
        Map<UUID, User> users = documentMapper.loadUsers(List.of(share.getSharedWith(), share.getSharedBy()));
        return toShareResponse(share, users);
    }

    // ---- Comments -------------------------------------------------------

    @Transactional
    public CollaborationDtos.CommentResponse addComment(AuthUser actor, UUID documentId,
                                                        CollaborationDtos.CommentRequest request) {
        DocumentAccessService.DocumentContext context = documentAccessService.loadCommentable(actor, documentId);
        String body = request.body().trim();
        if (body.isEmpty()) {
            throw ApiException.badRequest("Comment body cannot be blank");
        }
        DocumentComment comment = new DocumentComment();
        comment.setDocumentId(documentId);
        comment.setUserId(actor.id());
        comment.setBody(body);
        comment.setCreatedAt(Instant.now());
        comment = commentRepository.saveAndFlush(comment);
        auditService.log(actor, AuditActions.COMMENT_ADDED, "document", documentId,
                context.document().getCaseId(), Map.of("commentId", comment.getId(), "documentId", documentId));
        Map<UUID, User> users = new HashMap<>();
        users.put(actor.id(), actorAsUser(actor, null));
        return toCommentResponse(comment, users);
    }

    @Transactional(readOnly = true)
    public PageResponse<CollaborationDtos.CommentResponse> listComments(AuthUser actor, UUID documentId, int page,
                                                                        int size) {
        documentAccessService.loadReadable(actor, documentId);
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        Page<DocumentComment> comments = commentRepository.findByDocumentIdOrderByCreatedAtDesc(documentId,
                PageRequest.of(safePage, safeSize));
        Set<UUID> userIds = new LinkedHashSet<>();
        for (DocumentComment comment : comments.getContent()) {
            userIds.add(comment.getUserId());
        }
        Map<UUID, User> users = documentMapper.loadUsers(userIds);
        return PageResponse.from(comments, comment -> toCommentResponse(comment, users));
    }

    // ---- Approvals ------------------------------------------------------

    @Transactional
    public CollaborationDtos.ApprovalResponse requestApproval(AuthUser actor, UUID documentId,
                                                              CollaborationDtos.ApprovalRequestBody request) {
        DocumentAccessService.DocumentContext context = documentAccessService.loadEditable(actor, documentId,
                "REQUEST_APPROVAL");
        Document document = context.document();
        if (approvalRepository.existsByDocumentIdAndStatus(documentId, ApprovalStatus.PENDING)) {
            throw ApiException.conflict("This document already has a pending approval request");
        }
        UUID versionId = (request != null && request.versionId() != null)
                ? request.versionId()
                : document.getCurrentVersionId();
        if (versionId == null) {
            throw ApiException.conflict("Document has no version to approve");
        }
        if (!versionRepository.existsByDocumentIdAndId(documentId, versionId)) {
            throw ApiException.badRequest("Version does not belong to this document");
        }
        User reviewer;
        if (request != null && request.reviewerId() != null) {
            reviewer = userRepository.findById(request.reviewerId())
                    .orElseThrow(() -> ApiException.badRequest("Reviewer not found"));
        } else {
            reviewer = userRepository.findAll().stream()
                    .filter(u -> u.getStatus() == UserStatus.ACTIVE)
                    .filter(u -> accessPolicy.canApproveOrReject(AuthUser.from(u)))
                    .findFirst()
                    .orElseThrow(() -> ApiException.badRequest("No eligible active reviewer found"));
        }
        if (reviewer.getStatus() != UserStatus.ACTIVE) {
            throw ApiException.badRequest("Reviewer must be an active user");
        }
        if (!accessPolicy.canApproveOrReject(AuthUser.from(reviewer))) {
            throw ApiException.badRequest("The selected reviewer cannot approve or reject documents");
        }
        Instant now = Instant.now();
        Approval approval = new Approval();
        approval.setDocumentId(documentId);
        approval.setVersionId(versionId);
        approval.setRequestedBy(actor.id());
        approval.setReviewerId(reviewer.getId());
        approval.setStatus(ApprovalStatus.PENDING);
        approval.setRequestedAt(now);
        approval = approvalRepository.saveAndFlush(approval);

        document.setApprovalStatus(ApprovalStatus.PENDING);
        documentRepository.saveAndFlush(document);

        notificationService.create(reviewer.getId(), "APPROVAL_REQUESTED",
                "A document is awaiting your approval", documentId);
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("approvalId", approval.getId());
        details.put("documentId", documentId);
        details.put("versionId", versionId);
        details.put("reviewerId", reviewer.getId());
        auditService.log(actor, AuditActions.APPROVAL_REQUESTED, "document", documentId, document.getCaseId(),
                details);
        Map<UUID, User> users = new HashMap<>();
        users.put(actor.id(), actorAsUser(actor, null));
        users.put(reviewer.getId(), reviewer);
        return toApprovalResponse(approval, document, users);
    }

    @Transactional(readOnly = true)
    public PageResponse<CollaborationDtos.ApprovalResponse> listPendingForMe(AuthUser actor, int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        Pageable pageable = PageRequest.of(safePage, safeSize);
        Page<Approval> approvals = approvalRepository.findByReviewerIdAndStatusOrderByRequestedAtDesc(actor.id(),
                ApprovalStatus.PENDING, pageable);
        return mapApprovalPage(approvals);
    }

    @Transactional
    public CollaborationDtos.ApprovalResponse decideApproval(AuthUser actor, UUID approvalId,
                                                              CollaborationDtos.ApprovalDecisionRequest request) {
        Approval approval = approvalRepository.findById(approvalId)
                .orElseThrow(() -> ApiException.notFound("Approval not found"));
        Document document = documentRepository.findById(approval.getDocumentId())
                .orElseThrow(() -> ApiException.notFound("Document not found"));
        if (!accessPolicy.canDecideApproval(actor, approval.getReviewerId())) {
            auditService.logDeniedAccess(actor, document.getCaseId(), document.getId(), "DECIDE_APPROVAL");
            throw new AccessDeniedException("Only the assigned reviewer with an approving role can decide this approval");
        }
        if (approval.getStatus() != ApprovalStatus.PENDING) {
            throw ApiException.conflict("This approval has already been decided");
        }
        ApprovalStatus decision = request.decision();
        if (decision != ApprovalStatus.APPROVED && decision != ApprovalStatus.REJECTED) {
            throw ApiException.badRequest("Decision must be APPROVED or REJECTED");
        }
        String comment = request.comment() == null ? null : request.comment().trim();
        if (decision == ApprovalStatus.REJECTED && (comment == null || comment.isEmpty())) {
            throw ApiException.badRequest("A comment is required when rejecting a document");
        }
        Instant now = Instant.now();
        approval.setStatus(decision);
        approval.setComment(comment == null || comment.isEmpty() ? null : comment);
        approval.setDecidedAt(now);
        approval = approvalRepository.saveAndFlush(approval);

        document.setApprovalStatus(decision);
        documentRepository.saveAndFlush(document);

        String notificationType = decision == ApprovalStatus.APPROVED ? "APPROVAL_APPROVED" : "APPROVAL_REJECTED";
        String notificationMessage = decision == ApprovalStatus.APPROVED
                ? "Your document approval request was approved"
                : "Your document approval request was rejected";
        notificationService.create(approval.getRequestedBy(), notificationType, notificationMessage,
                document.getId());

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("approvalId", approval.getId());
        details.put("documentId", document.getId());
        details.put("versionId", approval.getVersionId());
        details.put("decision", decision.name());
        details.put("requestedBy", approval.getRequestedBy());
        auditService.log(actor, decision == ApprovalStatus.APPROVED ? AuditActions.APPROVAL_APPROVED
                        : AuditActions.APPROVAL_REJECTED,
                "document", document.getId(), document.getCaseId(), details);
        Map<UUID, User> users = documentMapper.loadUsers(List.of(approval.getRequestedBy(), approval.getReviewerId()));
        return toApprovalResponse(approval, document, users);
    }

    private PageResponse<CollaborationDtos.ApprovalResponse> mapApprovalPage(Page<Approval> approvals) {
        Set<UUID> documentIds = new LinkedHashSet<>();
        Set<UUID> userIds = new LinkedHashSet<>();
        for (Approval approval : approvals.getContent()) {
            documentIds.add(approval.getDocumentId());
            userIds.add(approval.getRequestedBy());
            userIds.add(approval.getReviewerId());
        }
        Map<UUID, Document> documents = new HashMap<>();
        if (!documentIds.isEmpty()) {
            documentRepository.findAllById(documentIds).forEach(doc -> documents.put(doc.getId(), doc));
        }
        Map<UUID, User> users = documentMapper.loadUsers(userIds);
        return PageResponse.from(approvals, approval -> toApprovalResponse(approval,
                documents.get(approval.getDocumentId()), users));
    }

    // ---- Legal holds ----------------------------------------------------

    @Transactional(readOnly = true)
    public List<CollaborationDtos.LegalHoldResponse> listActiveLegalHolds(AuthUser actor) {
        List<LegalHold> holds = legalHoldRepository.findByReleasedAtIsNullOrderByPlacedAtDesc();
        if (holds.isEmpty()) {
            return List.of();
        }
        List<LegalHold> visible = new ArrayList<>();
        Set<UUID> userIds = new LinkedHashSet<>();
        for (LegalHold hold : holds) {
            try {
                documentAccessService.loadReadable(actor, hold.getDocumentId());
                visible.add(hold);
                if (hold.getPlacedBy() != null) {
                    userIds.add(hold.getPlacedBy());
                }
            } catch (RuntimeException ignored) {
                // Filter out holds on documents the caller cannot read
            }
        }
        Map<UUID, User> users = documentMapper.loadUsers(userIds);
        return visible.stream().map(h -> documentMapper.toLegalHold(h, users)).toList();
    }

    @Transactional
    public CollaborationDtos.LegalHoldResponse placeLegalHold(AuthUser actor, UUID documentId,
                                                              CollaborationDtos.LegalHoldRequest request) {
        DocumentAccessService.DocumentContext context = documentAccessService.loadEditable(actor, documentId,
                "PLACE_LEGAL_HOLD");
        String reason = request.reason().trim();
        if (reason.isEmpty()) {
            throw ApiException.badRequest("A reason is required to place a legal hold");
        }
        if (legalHoldRepository.existsByDocumentIdAndReleasedAtIsNull(documentId)) {
            throw ApiException.conflict("This document already has an active legal hold");
        }
        LegalHold hold = new LegalHold();
        hold.setDocumentId(documentId);
        hold.setReason(reason);
        hold.setPlacedBy(actor.id());
        hold.setPlacedAt(Instant.now());
        hold = legalHoldRepository.saveAndFlush(hold);

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("holdId", hold.getId());
        details.put("documentId", documentId);
        details.put("reason", reason);
        auditService.log(actor, AuditActions.LEGAL_HOLD_PLACED, "document", documentId,
                context.document().getCaseId(), details);
        Map<UUID, User> users = new HashMap<>();
        users.put(actor.id(), actorAsUser(actor, null));
        return documentMapper.toLegalHold(hold, users);
    }

    @Transactional
    public CollaborationDtos.LegalHoldResponse releaseLegalHold(AuthUser actor, UUID documentId) {
        DocumentAccessService.DocumentContext context = documentAccessService.loadEditable(actor, documentId,
                "RELEASE_LEGAL_HOLD");
        LegalHold hold = legalHoldRepository.findByDocumentIdAndReleasedAtIsNull(documentId)
                .orElseThrow(() -> ApiException.notFound("No active legal hold exists for this document"));
        hold.setReleasedBy(actor.id());
        hold.setReleasedAt(Instant.now());
        hold = legalHoldRepository.saveAndFlush(hold);

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("holdId", hold.getId());
        details.put("documentId", documentId);
        auditService.log(actor, AuditActions.LEGAL_HOLD_RELEASED, "document", documentId,
                context.document().getCaseId(), details);
        Map<UUID, User> users = documentMapper.loadUsers(List.of(actor.id(), hold.getPlacedBy()));
        return documentMapper.toLegalHold(hold, users);
    }

    // ---- Mappers / report helpers --------------------------------------

    List<CollaborationDtos.ShareResponse> sharesForReport(UUID documentId) {
        List<DocumentShare> shares = shareRepository.findByDocumentIdOrderByCreatedAtDesc(documentId);
        Set<UUID> userIds = new LinkedHashSet<>();
        for (DocumentShare share : shares) {
            userIds.add(share.getSharedWith());
            userIds.add(share.getSharedBy());
        }
        Map<UUID, User> users = documentMapper.loadUsers(userIds);
        return shares.stream().map(share -> toShareResponse(share, users)).toList();
    }

    List<CollaborationDtos.CommentResponse> commentsForReport(UUID documentId) {
        List<DocumentComment> comments = commentRepository.findByDocumentIdOrderByCreatedAtAsc(documentId);
        Set<UUID> userIds = new LinkedHashSet<>();
        for (DocumentComment comment : comments) {
            userIds.add(comment.getUserId());
        }
        Map<UUID, User> users = documentMapper.loadUsers(userIds);
        return comments.stream().map(comment -> toCommentResponse(comment, users)).toList();
    }

    List<CollaborationDtos.ApprovalResponse> approvalsForReport(Document document) {
        List<Approval> approvals = approvalRepository.findByDocumentIdOrderByRequestedAtAsc(document.getId());
        Set<UUID> userIds = new LinkedHashSet<>();
        for (Approval approval : approvals) {
            userIds.add(approval.getRequestedBy());
            userIds.add(approval.getReviewerId());
        }
        Map<UUID, User> users = documentMapper.loadUsers(userIds);
        return approvals.stream().map(approval -> toApprovalResponse(approval, document, users)).toList();
    }

    List<CollaborationDtos.LegalHoldResponse> holdsForReport(UUID documentId) {
        List<LegalHold> holds = legalHoldRepository.findByDocumentIdOrderByPlacedAtDesc(documentId);
        Set<UUID> userIds = new LinkedHashSet<>();
        for (LegalHold hold : holds) {
            userIds.add(hold.getPlacedBy());
            if (hold.getReleasedBy() != null) {
                userIds.add(hold.getReleasedBy());
            }
        }
        Map<UUID, User> users = documentMapper.loadUsers(userIds);
        return holds.stream().map(hold -> documentMapper.toLegalHold(hold, users)).toList();
    }

    private CollaborationDtos.ShareResponse toShareResponse(DocumentShare share, Map<UUID, User> users) {
        User target = users.get(share.getSharedWith());
        User sharer = users.get(share.getSharedBy());
        return new CollaborationDtos.ShareResponse(
                share.getId(),
                share.getDocumentId(),
                share.getSharedWith(),
                target == null ? null : target.getEmail(),
                target == null ? null : target.getFullName(),
                share.getSharedBy(),
                sharer == null ? null : sharer.getFullName(),
                share.getAccess(),
                share.getExpiresAt(),
                share.getRevokedAt(),
                share.getCreatedAt());
    }

    private CollaborationDtos.CommentResponse toCommentResponse(DocumentComment comment, Map<UUID, User> users) {
        User user = users.get(comment.getUserId());
        return new CollaborationDtos.CommentResponse(
                comment.getId(),
                comment.getDocumentId(),
                comment.getUserId(),
                user == null ? null : user.getEmail(),
                user == null ? null : user.getFullName(),
                comment.getBody(),
                comment.getCreatedAt());
    }

    private CollaborationDtos.ApprovalResponse toApprovalResponse(Approval approval, Document document,
                                                                  Map<UUID, User> users) {
        User requester = users.get(approval.getRequestedBy());
        User reviewer = users.get(approval.getReviewerId());
        return new CollaborationDtos.ApprovalResponse(
                approval.getId(),
                approval.getDocumentId(),
                document == null ? null : document.getTitle(),
                approval.getVersionId(),
                approval.getRequestedBy(),
                requester == null ? null : requester.getFullName(),
                approval.getReviewerId(),
                reviewer == null ? null : reviewer.getFullName(),
                approval.getStatus(),
                approval.getComment(),
                approval.getRequestedAt(),
                approval.getDecidedAt());
    }

    private static String displayName(User user) {
        return user == null ? null : user.getFullName();
    }

    private static User actorAsUser(AuthUser actor, User existing) {
        if (existing != null) {
            return existing;
        }
        User synthetic = new User();
        synthetic.setId(actor.id());
        synthetic.setEmail(actor.email());
        synthetic.setFullName(actor.fullName());
        synthetic.setRole(actor.role());
        return synthetic;
    }
}
