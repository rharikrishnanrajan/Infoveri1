package com.legaldms.dmsbackend.web;

import com.legaldms.dmsbackend.domain.ApprovalStatus;
import com.legaldms.dmsbackend.security.AuthUser;
import com.legaldms.dmsbackend.service.CollaborationService;
import com.legaldms.dmsbackend.web.dto.CollaborationDtos;
import com.legaldms.dmsbackend.web.dto.PageResponse;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class ApprovalController {

    private final CollaborationService collaborationService;

    public ApprovalController(CollaborationService collaborationService) {
        this.collaborationService = collaborationService;
    }

    @PostMapping("/documents/{documentId}/approvals")
    @PreAuthorize("isAuthenticated()")
    @ResponseStatus(HttpStatus.CREATED)
    public CollaborationDtos.ApprovalResponse requestApproval(
            @AuthenticationPrincipal AuthUser actor,
            @PathVariable UUID documentId,
            @Valid @RequestBody(required = false) CollaborationDtos.ApprovalRequestBody request) {
        return collaborationService.requestApproval(actor, documentId, request);
    }

    @GetMapping("/approvals/pending")
    @PreAuthorize("isAuthenticated()")
    public PageResponse<CollaborationDtos.ApprovalResponse> pendingForMe(
            @AuthenticationPrincipal AuthUser actor,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return collaborationService.listPendingForMe(actor, page, size);
    }

    @PostMapping("/approvals/{approvalId}/approve")
    @PreAuthorize("isAuthenticated()")
    public CollaborationDtos.ApprovalResponse approve(
            @AuthenticationPrincipal AuthUser actor,
            @PathVariable UUID approvalId,
            @Valid @RequestBody(required = false) CollaborationDtos.ApprovalApproveRequest request) {
        String comment = request == null ? null : request.comment();
        return collaborationService.decideApproval(actor, approvalId,
                new CollaborationDtos.ApprovalDecisionRequest(ApprovalStatus.APPROVED, comment));
    }

    @PostMapping("/approvals/{approvalId}/reject")
    @PreAuthorize("isAuthenticated()")
    public CollaborationDtos.ApprovalResponse reject(
            @AuthenticationPrincipal AuthUser actor,
            @PathVariable UUID approvalId,
            @Valid @RequestBody CollaborationDtos.ApprovalRejectRequest request) {
        return collaborationService.decideApproval(actor, approvalId,
                new CollaborationDtos.ApprovalDecisionRequest(ApprovalStatus.REJECTED, request.comment()));
    }

    @PostMapping("/approvals/{approvalId}/decision")
    @PreAuthorize("isAuthenticated()")
    public CollaborationDtos.ApprovalResponse decide(
            @AuthenticationPrincipal AuthUser actor,
            @PathVariable UUID approvalId,
            @Valid @RequestBody CollaborationDtos.ApprovalDecisionRequest request) {
        return collaborationService.decideApproval(actor, approvalId, request);
    }
}
