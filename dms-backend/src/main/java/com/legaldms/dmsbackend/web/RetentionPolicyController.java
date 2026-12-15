package com.legaldms.dmsbackend.web;

import com.legaldms.dmsbackend.security.AuthUser;
import com.legaldms.dmsbackend.service.RetentionPolicyService;
import com.legaldms.dmsbackend.web.dto.CollaborationDtos;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/retention-policies")
public class RetentionPolicyController {

    private final RetentionPolicyService retentionPolicyService;

    public RetentionPolicyController(RetentionPolicyService retentionPolicyService) {
        this.retentionPolicyService = retentionPolicyService;
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public List<CollaborationDtos.RetentionPolicyResponse> list() {
        return retentionPolicyService.list();
    }

    @PostMapping
    @PreAuthorize("@accessPolicy.canManageRetentionPolicies(principal)")
    @ResponseStatus(HttpStatus.CREATED)
    public CollaborationDtos.RetentionPolicyResponse create(
            @AuthenticationPrincipal AuthUser actor,
            @Valid @RequestBody CollaborationDtos.RetentionPolicyRequest request) {
        return retentionPolicyService.create(actor, request);
    }

    @PutMapping("/{policyId}")
    @PreAuthorize("@accessPolicy.canManageRetentionPolicies(principal)")
    public CollaborationDtos.RetentionPolicyResponse update(
            @AuthenticationPrincipal AuthUser actor,
            @PathVariable UUID policyId,
            @Valid @RequestBody CollaborationDtos.RetentionPolicyRequest request) {
        return retentionPolicyService.update(actor, policyId, request);
    }
}
