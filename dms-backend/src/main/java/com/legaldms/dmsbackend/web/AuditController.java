package com.legaldms.dmsbackend.web;

import com.legaldms.dmsbackend.security.AuthUser;
import com.legaldms.dmsbackend.service.AuditQueryService;
import com.legaldms.dmsbackend.web.dto.AuditDtos;
import com.legaldms.dmsbackend.web.dto.PageResponse;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/audit")
@PreAuthorize("@accessPolicy.canViewAudit(principal)")
public class AuditController {

    private final AuditQueryService auditQueryService;

    public AuditController(AuditQueryService auditQueryService) {
        this.auditQueryService = auditQueryService;
    }

    @GetMapping
    public PageResponse<AuditDtos.AuditEntryResponse> list(
            @AuthenticationPrincipal AuthUser actor,
            @RequestParam(required = false) String user,
            @RequestParam(required = false) UUID userId,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) UUID caseId,
            @RequestParam(required = false) UUID entityId,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return auditQueryService.list(actor, user, userId, action, caseId, entityId, from, to, page, size);
    }

    @GetMapping("/verify")
    public AuditDtos.AuditVerifyResponse verify(@AuthenticationPrincipal AuthUser actor) {
        return auditQueryService.verifyChain(actor);
    }
}
