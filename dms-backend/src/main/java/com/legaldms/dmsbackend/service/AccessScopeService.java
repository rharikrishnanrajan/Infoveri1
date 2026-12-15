package com.legaldms.dmsbackend.service;

import com.legaldms.dmsbackend.domain.AccessLevel;
import com.legaldms.dmsbackend.domain.CaseFile;
import com.legaldms.dmsbackend.domain.CaseMember;
import com.legaldms.dmsbackend.domain.ClassificationLevel;
import com.legaldms.dmsbackend.domain.DocumentShare;
import com.legaldms.dmsbackend.repository.CaseMemberRepository;
import com.legaldms.dmsbackend.repository.CaseRepository;
import com.legaldms.dmsbackend.repository.DocumentShareRepository;
import com.legaldms.dmsbackend.security.AccessPolicy;
import com.legaldms.dmsbackend.security.AuthUser;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Resolves a user's document visibility into case-id and shared-document
 * scopes using {@link AccessPolicy}. Used by search and dashboard so those
 * features do not re-implement access rules in SQL.
 */
@Service
public class AccessScopeService {

    public record AccessScope(boolean fullVisibility,
                              Set<UUID> fullAccessCaseIds,
                              Set<UUID> limitedCaseIds,
                              Set<UUID> sharedDocumentIds,
                              Set<UUID> accessibleCaseIds) {

        public Set<UUID> allDocumentCaseIds() {
            Set<UUID> ids = new LinkedHashSet<>(fullAccessCaseIds);
            ids.addAll(limitedCaseIds);
            return ids;
        }
    }

    private final CaseRepository caseRepository;
    private final CaseMemberRepository caseMemberRepository;
    private final DocumentShareRepository documentShareRepository;
    private final AccessPolicy accessPolicy;

    public AccessScopeService(CaseRepository caseRepository, CaseMemberRepository caseMemberRepository,
                              DocumentShareRepository documentShareRepository, AccessPolicy accessPolicy) {
        this.caseRepository = caseRepository;
        this.caseMemberRepository = caseMemberRepository;
        this.documentShareRepository = documentShareRepository;
        this.accessPolicy = accessPolicy;
    }

    @Transactional(readOnly = true)
    public AccessScope resolve(AuthUser actor) {
        List<CaseFile> cases = caseRepository.findAll();
        if (actor == null) {
            return new AccessScope(false, Set.of(), Set.of(), Set.of(), Set.of());
        }
        boolean fullVisibility = accessPolicy.isAdmin(actor) || accessPolicy.isAuditor(actor);
        if (fullVisibility) {
            Set<UUID> allCaseIds = new LinkedHashSet<>();
            for (CaseFile caseFile : cases) {
                allCaseIds.add(caseFile.getId());
            }
            return new AccessScope(true, allCaseIds, Set.of(), Set.of(), allCaseIds);
        }

        Map<UUID, AccessLevel> memberships = new HashMap<>();
        for (CaseMember member : caseMemberRepository.findByUserId(actor.id())) {
            memberships.put(member.getCaseId(), member.getAccess());
        }
        Set<UUID> fullCaseIds = new LinkedHashSet<>();
        Set<UUID> limitedCaseIds = new LinkedHashSet<>();
        Set<UUID> accessibleCaseIds = new LinkedHashSet<>();
        for (CaseFile caseFile : cases) {
            AccessLevel membership = memberships.get(caseFile.getId());
            if (!accessPolicy.canReadCase(actor, caseFile.getLeadOfficerId(), membership)) {
                continue;
            }
            accessibleCaseIds.add(caseFile.getId());
            if (accessPolicy.canReadDocument(actor, caseFile.getLeadOfficerId(), membership,
                    ClassificationLevel.SECRET, null)) {
                fullCaseIds.add(caseFile.getId());
            } else if (accessPolicy.canReadDocument(actor, caseFile.getLeadOfficerId(), membership,
                    ClassificationLevel.CONFIDENTIAL, null)) {
                limitedCaseIds.add(caseFile.getId());
            }
        }

        Set<UUID> sharedDocumentIds = new LinkedHashSet<>();
        Map<UUID, Set<AccessLevel>> shareAccesses = new HashMap<>();
        for (DocumentShare share : documentShareRepository.findActiveBySharedWith(actor.id(), Instant.now())) {
            shareAccesses.computeIfAbsent(share.getDocumentId(), id -> new HashSet<>()).add(share.getAccess());
        }
        for (Map.Entry<UUID, Set<AccessLevel>> entry : shareAccesses.entrySet()) {
            AccessLevel highest = accessPolicy.highestShareAccess(entry.getValue());
            if (highest != null && accessPolicy.canReadDocument(actor, null, null, ClassificationLevel.SECRET,
                    highest)) {
                sharedDocumentIds.add(entry.getKey());
            }
        }
        return new AccessScope(false, fullCaseIds, limitedCaseIds, sharedDocumentIds, accessibleCaseIds);
    }
}
