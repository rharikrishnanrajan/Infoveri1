package com.legaldms.dmsbackend.service;

import com.legaldms.dmsbackend.audit.AuditActions;
import com.legaldms.dmsbackend.audit.AuditService;
import com.legaldms.dmsbackend.domain.DocumentType;
import com.legaldms.dmsbackend.domain.RetentionPolicy;
import com.legaldms.dmsbackend.repository.RetentionPolicyRepository;
import com.legaldms.dmsbackend.security.AccessPolicy;
import com.legaldms.dmsbackend.security.AuthUser;
import com.legaldms.dmsbackend.web.ApiException;
import com.legaldms.dmsbackend.web.dto.CollaborationDtos;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RetentionPolicyService {

    private final RetentionPolicyRepository retentionPolicyRepository;
    private final AccessPolicy accessPolicy;
    private final AuditService auditService;

    public RetentionPolicyService(RetentionPolicyRepository retentionPolicyRepository, AccessPolicy accessPolicy,
                                  AuditService auditService) {
        this.retentionPolicyRepository = retentionPolicyRepository;
        this.accessPolicy = accessPolicy;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<CollaborationDtos.RetentionPolicyResponse> list() {
        return retentionPolicyRepository.findAll(Sort.by(Sort.Direction.ASC, "name")).stream()
                .map(RetentionPolicyService::toResponse)
                .toList();
    }

    @Transactional
    public CollaborationDtos.RetentionPolicyResponse create(AuthUser actor,
                                                            CollaborationDtos.RetentionPolicyRequest request) {
        requireAdmin(actor);
        validatePolicy(request);
        String name = request.name().trim();
        if (retentionPolicyRepository.existsByNameIgnoreCase(name)) {
            throw ApiException.conflict("A retention policy with this name already exists");
        }
        RetentionPolicy policy = new RetentionPolicy();
        apply(policy, request, name);
        policy = retentionPolicyRepository.saveAndFlush(policy);
        auditService.log(actor, AuditActions.RETENTION_POLICY_CREATED, "retention_policy", policy.getId(), null,
                Map.of("name", policy.getName()));
        return toResponse(policy);
    }

    @Transactional
    public CollaborationDtos.RetentionPolicyResponse update(AuthUser actor, UUID policyId,
                                                            CollaborationDtos.RetentionPolicyRequest request) {
        requireAdmin(actor);
        validatePolicy(request);
        RetentionPolicy policy = retentionPolicyRepository.findById(policyId)
                .orElseThrow(() -> ApiException.notFound("Retention policy not found"));
        String name = request.name().trim();
        retentionPolicyRepository.findByNameIgnoreCase(name).ifPresent(existing -> {
            if (!existing.getId().equals(policyId)) {
                throw ApiException.conflict("A retention policy with this name already exists");
            }
        });
        apply(policy, request, name);
        policy = retentionPolicyRepository.saveAndFlush(policy);
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("name", policy.getName());
        details.put("retentionYears", policy.getRetentionYears());
        details.put("keepUntilCaseClosed", policy.isKeepUntilCaseClosed());
        auditService.log(actor, AuditActions.RETENTION_POLICY_UPDATED, "retention_policy", policy.getId(), null,
                details);
        return toResponse(policy);
    }

    private void requireAdmin(AuthUser actor) {
        if (!accessPolicy.canManageRetentionPolicies(actor)) {
            throw new AccessDeniedException("Administrator access is required");
        }
    }

    private static void validatePolicy(CollaborationDtos.RetentionPolicyRequest request) {
        if (request.retentionYears() == null && !request.keepUntilCaseClosed()) {
            throw ApiException.badRequest("Provide retention years or enable keep until case closed");
        }
    }

    private static void apply(RetentionPolicy policy, CollaborationDtos.RetentionPolicyRequest request, String name) {
        policy.setName(name);
        policy.setAppliesTo(request.appliesTo().toArray(new DocumentType[0]));
        policy.setRetentionYears(request.retentionYears());
        policy.setKeepUntilCaseClosed(request.keepUntilCaseClosed());
    }

    private static CollaborationDtos.RetentionPolicyResponse toResponse(RetentionPolicy policy) {
        List<DocumentType> appliesTo = policy.getAppliesTo() == null ? List.of()
                : Arrays.asList(policy.getAppliesTo());
        return new CollaborationDtos.RetentionPolicyResponse(
                policy.getId(),
                policy.getName(),
                appliesTo,
                policy.getRetentionYears(),
                policy.isKeepUntilCaseClosed(),
                policy.getCreatedAt());
    }
}
