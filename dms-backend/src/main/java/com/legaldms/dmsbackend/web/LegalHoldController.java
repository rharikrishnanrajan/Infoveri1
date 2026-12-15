package com.legaldms.dmsbackend.web;

import com.legaldms.dmsbackend.security.AuthUser;
import com.legaldms.dmsbackend.service.CollaborationService;
import com.legaldms.dmsbackend.web.dto.CollaborationDtos;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/documents/{documentId}/legal-holds")
public class LegalHoldController {

    private final CollaborationService collaborationService;

    public LegalHoldController(CollaborationService collaborationService) {
        this.collaborationService = collaborationService;
    }

    @PostMapping
    @PreAuthorize("isAuthenticated()")
    @ResponseStatus(HttpStatus.CREATED)
    public CollaborationDtos.LegalHoldResponse place(@AuthenticationPrincipal AuthUser actor,
                                                     @PathVariable UUID documentId,
                                                     @Valid @RequestBody CollaborationDtos.LegalHoldRequest request) {
        return collaborationService.placeLegalHold(actor, documentId, request);
    }

    @PostMapping("/release")
    @PreAuthorize("isAuthenticated()")
    public CollaborationDtos.LegalHoldResponse release(@AuthenticationPrincipal AuthUser actor,
                                                       @PathVariable UUID documentId) {
        return collaborationService.releaseLegalHold(actor, documentId);
    }
}
