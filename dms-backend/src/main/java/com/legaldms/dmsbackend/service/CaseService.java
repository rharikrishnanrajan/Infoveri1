package com.legaldms.dmsbackend.service;

import com.legaldms.dmsbackend.audit.AuditActions;
import com.legaldms.dmsbackend.audit.AuditService;
import com.legaldms.dmsbackend.domain.AccessLevel;
import com.legaldms.dmsbackend.domain.CaseFile;
import com.legaldms.dmsbackend.domain.CaseMember;
import com.legaldms.dmsbackend.domain.CaseMemberId;
import com.legaldms.dmsbackend.domain.CaseStatus;
import com.legaldms.dmsbackend.domain.User;
import com.legaldms.dmsbackend.domain.UserRole;
import com.legaldms.dmsbackend.repository.CaseMemberRepository;
import com.legaldms.dmsbackend.repository.CaseRepository;
import com.legaldms.dmsbackend.repository.DocumentRepository;
import com.legaldms.dmsbackend.repository.UserRepository;
import com.legaldms.dmsbackend.security.AccessPolicy;
import com.legaldms.dmsbackend.security.AuthUser;
import com.legaldms.dmsbackend.web.ApiException;
import com.legaldms.dmsbackend.web.dto.CaseDtos;
import com.legaldms.dmsbackend.web.dto.PageResponse;
import jakarta.persistence.criteria.Predicate;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CaseService {

    private final CaseRepository caseRepository;
    private final CaseMemberRepository caseMemberRepository;
    private final DocumentRepository documentRepository;
    private final UserRepository userRepository;
    private final CaseAccessService caseAccessService;
    private final AccessScopeService accessScopeService;
    private final AccessPolicy accessPolicy;
    private final AuditService auditService;

    public CaseService(CaseRepository caseRepository, CaseMemberRepository caseMemberRepository,
                       DocumentRepository documentRepository,
                       UserRepository userRepository, CaseAccessService caseAccessService,
                       AccessScopeService accessScopeService, AccessPolicy accessPolicy, AuditService auditService) {
        this.caseRepository = caseRepository;
        this.caseMemberRepository = caseMemberRepository;
        this.documentRepository = documentRepository;
        this.userRepository = userRepository;
        this.caseAccessService = caseAccessService;
        this.accessScopeService = accessScopeService;
        this.accessPolicy = accessPolicy;
        this.auditService = auditService;
    }

    @Transactional
    public CaseDtos.CaseResponse create(AuthUser actor, CaseDtos.CreateCaseRequest request) {
        if (!accessPolicy.canCreateCase(actor)) {
            throw new AccessDeniedException("Your role cannot create cases");
        }
        String caseNumber = request.caseNumber().trim();
        if (caseRepository.existsByCaseNumberIgnoreCase(caseNumber)) {
            throw ApiException.conflict("A case with this case number already exists");
        }
        User lead = userRepository.findById(request.leadOfficerId())
                .orElseThrow(() -> ApiException.badRequest("Lead officer not found"));
        CaseStatus status = request.status() == null ? CaseStatus.UNDER_INVESTIGATION : request.status();
        Instant now = Instant.now();
        CaseFile caseFile = new CaseFile();
        caseFile.setCaseNumber(caseNumber);
        caseFile.setTitle(request.title().trim());
        caseFile.setDescription(request.description());
        caseFile.setClassification(request.classification());
        caseFile.setStatus(status);
        caseFile.setLeadOfficerId(lead.getId());
        caseFile.setCreatedBy(actor.id());
        caseFile.setClosedAt(status == CaseStatus.CLOSED ? now : null);
        caseFile = caseRepository.saveAndFlush(caseFile);

        AccessLevel myAccess = accessPolicy.effectiveCaseAccess(actor, caseFile.getLeadOfficerId(), null);
        if (!actor.id().equals(lead.getId()) && actor.role() != UserRole.ADMIN) {
            CaseMember member = new CaseMember();
            member.setCaseId(caseFile.getId());
            member.setUserId(actor.id());
            member.setAccess(AccessLevel.EDIT);
            member.setAddedBy(actor.id());
            member.setAddedAt(now);
            caseMemberRepository.save(member);
            myAccess = AccessLevel.EDIT;
        }

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("caseNumber", caseFile.getCaseNumber());
        details.put("title", caseFile.getTitle());
        details.put("classification", caseFile.getClassification().name());
        details.put("leadOfficerId", caseFile.getLeadOfficerId());
        auditService.log(actor, AuditActions.CASE_CREATED, "case", caseFile.getId(), caseFile.getId(), details);

        return toResponse(caseFile, myAccess, Map.of(lead.getId(), lead));
    }

    @Transactional(readOnly = true)
    public PageResponse<CaseDtos.CaseResponse> list(AuthUser actor, CaseStatus status, String q, int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        AccessScopeService.AccessScope scope = accessScopeService.resolve(actor);
        if (scope.accessibleCaseIds().isEmpty()) {
            return PageResponse.of(List.of(), safePage, safeSize, 0);
        }
        Specification<CaseFile> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(root.get("id").in(scope.accessibleCaseIds()));
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (q != null && !q.isBlank()) {
                String pattern = "%" + q.trim().toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("caseNumber")), pattern),
                        cb.like(cb.lower(root.get("title")), pattern),
                        cb.like(cb.lower(cb.coalesce(root.get("description"), "")), pattern)));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        Page<CaseFile> cases = caseRepository.findAll(spec,
                PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt")));
        Map<UUID, AccessLevel> memberships = caseMemberRepository.findByUserId(actor.id()).stream()
                .collect(Collectors.toMap(CaseMember::getCaseId, CaseMember::getAccess, (a, b) -> a));
        Map<UUID, User> users = usersById(cases.getContent());
        return PageResponse.from(cases, c -> toResponse(c,
                accessPolicy.effectiveCaseAccess(actor, c.getLeadOfficerId(), memberships.get(c.getId())), users));
    }

    @Transactional(readOnly = true)
    public CaseDtos.CaseResponse get(AuthUser actor, UUID caseId) {
        CaseAccessService.CaseContext context = caseAccessService.requireAccess(actor, caseId);
        CaseFile caseFile = context.caseFile();
        AccessLevel myAccess = accessPolicy.effectiveCaseAccess(actor, caseFile.getLeadOfficerId(),
                context.membershipAccess());
        return toResponse(caseFile, myAccess, usersById(List.of(caseFile)));
    }

    @Transactional
    public CaseDtos.CaseResponse update(AuthUser actor, UUID caseId, CaseDtos.UpdateCaseRequest request) {
        CaseAccessService.CaseContext context = caseAccessService.requireAccess(actor, caseId, AccessLevel.EDIT,
                "EDIT_CASE");
        if (request.title() == null && request.description() == null && request.classification() == null
                && request.status() == null && request.leadOfficerId() == null) {
            throw ApiException.badRequest("No fields to update");
        }
        CaseFile caseFile = context.caseFile();
        Map<String, Object> changed = new LinkedHashMap<>();
        if (request.title() != null) {
            if (request.title().isBlank()) {
                throw ApiException.badRequest("Title cannot be blank");
            }
            caseFile.setTitle(request.title().trim());
            changed.put("title", caseFile.getTitle());
        }
        if (request.description() != null) {
            caseFile.setDescription(request.description());
            changed.put("description", "updated");
        }
        if (request.classification() != null) {
            caseFile.setClassification(request.classification());
            changed.put("classification", request.classification().name());
        }
        if (request.status() != null && request.status() != caseFile.getStatus()) {
            caseFile.setStatus(request.status());
            caseFile.setClosedAt(request.status() == CaseStatus.CLOSED ? Instant.now() : null);
            changed.put("status", request.status().name());
        }
        if (request.leadOfficerId() != null) {
            User lead = userRepository.findById(request.leadOfficerId())
                    .orElseThrow(() -> ApiException.badRequest("Lead officer not found"));
            caseFile.setLeadOfficerId(lead.getId());
            changed.put("leadOfficerId", lead.getId());
        }
        caseFile = caseRepository.saveAndFlush(caseFile);
        auditService.log(actor, AuditActions.CASE_UPDATED, "case", caseFile.getId(), caseFile.getId(), changed);
        return toResponse(caseFile, accessPolicy.effectiveCaseAccess(actor, caseFile.getLeadOfficerId(),
                context.membershipAccess()), usersById(List.of(caseFile)));
    }

    @Transactional
    public CaseDtos.CaseResponse changeStatus(AuthUser actor, UUID caseId, CaseDtos.ChangeCaseStatusRequest request) {
        CaseAccessService.CaseContext context = caseAccessService.requireAccess(actor, caseId, AccessLevel.EDIT,
                "CHANGE_CASE_STATUS");
        CaseFile caseFile = context.caseFile();
        CaseStatus previous = caseFile.getStatus();
        if (previous == request.status()) {
            return toResponse(caseFile, accessPolicy.effectiveCaseAccess(actor, caseFile.getLeadOfficerId(),
                    context.membershipAccess()), usersById(List.of(caseFile)));
        }
        caseFile.setStatus(request.status());
        caseFile.setClosedAt(request.status() == CaseStatus.CLOSED ? Instant.now() : null);
        caseFile = caseRepository.saveAndFlush(caseFile);
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("from", previous.name());
        details.put("to", request.status().name());
        auditService.log(actor, AuditActions.CASE_STATUS_CHANGED, "case", caseFile.getId(), caseFile.getId(), details);
        return toResponse(caseFile, accessPolicy.effectiveCaseAccess(actor, caseFile.getLeadOfficerId(),
                context.membershipAccess()), usersById(List.of(caseFile)));
    }

    @Transactional(readOnly = true)
    public PageResponse<CaseDtos.CaseMemberResponse> listMembers(AuthUser actor, UUID caseId, int page, int size) {
        caseAccessService.requireAccess(actor, caseId);
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        Page<CaseMember> members = caseMemberRepository.findByCaseId(caseId,
                PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.ASC, "addedAt")));
        Set<UUID> userIds = members.getContent().stream().map(CaseMember::getUserId).collect(Collectors.toSet());
        Map<UUID, User> users = userRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(User::getId, u -> u));
        return PageResponse.from(members, m -> toMemberResponse(m, users.get(m.getUserId())));
    }

    @Transactional
    public CaseDtos.CaseMemberResponse addMember(AuthUser actor, UUID caseId, CaseDtos.AddMemberRequest request) {
        CaseAccessService.CaseContext context = caseAccessService.requireAccess(actor, caseId, AccessLevel.EDIT,
                "ADD_CASE_MEMBER");
        CaseFile caseFile = context.caseFile();
        User target = userRepository.findById(request.userId())
                .orElseThrow(() -> ApiException.badRequest("User not found"));
        if (target.getId().equals(caseFile.getLeadOfficerId())) {
            throw ApiException.badRequest("The lead officer already has full access to the case");
        }
        if (caseMemberRepository.existsByCaseIdAndUserId(caseId, target.getId())) {
            throw ApiException.conflict("User is already a member of this case");
        }
        CaseMember member = new CaseMember();
        member.setCaseId(caseId);
        member.setUserId(target.getId());
        member.setAccess(request.access());
        member.setAddedBy(actor.id());
        member.setAddedAt(Instant.now());
        member = caseMemberRepository.saveAndFlush(member);
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("userId", target.getId());
        details.put("access", request.access().name());
        auditService.log(actor, AuditActions.CASE_MEMBER_ADDED, "case", caseId, caseId, details);
        return toMemberResponse(member, target);
    }

    @Transactional
    public CaseDtos.CaseMemberResponse updateMember(AuthUser actor, UUID caseId, UUID userId,
                                                    CaseDtos.UpdateMemberAccessRequest request) {
        CaseAccessService.CaseContext context = caseAccessService.requireAccess(actor, caseId, AccessLevel.EDIT,
                "UPDATE_CASE_MEMBER");
        if (context.caseFile().getLeadOfficerId() != null && context.caseFile().getLeadOfficerId().equals(userId)) {
            throw ApiException.badRequest("The lead officer's access cannot be reduced");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> ApiException.badRequest("User not found"));
        CaseMember existing = caseMemberRepository.findById(new CaseMemberId(caseId, userId)).orElse(null);
        if (existing == null) {
            CaseMember member = new CaseMember();
            member.setCaseId(caseId);
            member.setUserId(userId);
            member.setAccess(request.access());
            member.setAddedBy(actor.id());
            member.setAddedAt(Instant.now());
            member = caseMemberRepository.saveAndFlush(member);
            Map<String, Object> details = new LinkedHashMap<>();
            details.put("userId", userId);
            details.put("access", request.access().name());
            auditService.log(actor, AuditActions.CASE_MEMBER_ADDED, "case", caseId, caseId, details);
            return toMemberResponse(member, user);
        }
        AccessLevel previous = existing.getAccess();
        existing.setAccess(request.access());
        existing = caseMemberRepository.saveAndFlush(existing);
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("userId", userId);
        details.put("from", previous.name());
        details.put("to", request.access().name());
        auditService.log(actor, AuditActions.CASE_MEMBER_UPDATED, "case", caseId, caseId, details);
        return toMemberResponse(existing, user);
    }

    @Transactional
    public void removeMember(AuthUser actor, UUID caseId, UUID userId) {
        CaseAccessService.CaseContext context = caseAccessService.requireAccess(actor, caseId, AccessLevel.EDIT,
                "REMOVE_CASE_MEMBER");
        CaseMember member = caseMemberRepository.findById(new CaseMemberId(caseId, userId))
                .orElseThrow(() -> ApiException.notFound("Case member not found"));
        if (context.caseFile().getLeadOfficerId() != null && context.caseFile().getLeadOfficerId().equals(userId)) {
            throw ApiException.badRequest("The lead officer cannot be removed as a member; change the lead officer instead");
        }
        caseMemberRepository.delete(member);
        caseMemberRepository.flush();
        auditService.log(actor, AuditActions.CASE_MEMBER_REMOVED, "case", caseId, caseId,
                Map.of("userId", userId));
    }

    private Map<UUID, User> usersById(List<CaseFile> cases) {
        Set<UUID> ids = cases.stream()
                .flatMap(c -> java.util.stream.Stream.of(c.getLeadOfficerId(), c.getCreatedBy()))
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<UUID, User> users = new HashMap<>();
        if (!ids.isEmpty()) {
            userRepository.findAllById(ids).forEach(u -> users.put(u.getId(), u));
        }
        return users;
    }

    private CaseDtos.CaseResponse toResponse(CaseFile c, AccessLevel myAccess, Map<UUID, User> users) {
        User lead = c.getLeadOfficerId() == null ? null : users.get(c.getLeadOfficerId());
        User creator = c.getCreatedBy() == null ? null : users.get(c.getCreatedBy());
        long memberCount = caseMemberRepository.countByCaseId(c.getId());
        long documentCount = documentRepository.countByCaseId(c.getId());
        return new CaseDtos.CaseResponse(
                c.getId(), c.getCaseNumber(), c.getTitle(), c.getDescription(), c.getClassification(), c.getStatus(),
                c.getLeadOfficerId(), lead == null ? null : lead.getFullName(),
                c.getCreatedBy(), creator == null ? null : creator.getFullName(),
                c.getCreatedAt(), c.getUpdatedAt(), c.getClosedAt(), myAccess, memberCount, documentCount);
    }

    private CaseDtos.CaseMemberResponse toMemberResponse(CaseMember member, User user) {
        return new CaseDtos.CaseMemberResponse(
                member.getCaseId(), member.getUserId(),
                user == null ? null : user.getEmail(),
                user == null ? null : user.getFullName(),
                user == null ? null : user.getRole(),
                member.getAccess(), member.getAddedBy(), member.getAddedAt());
    }
}
