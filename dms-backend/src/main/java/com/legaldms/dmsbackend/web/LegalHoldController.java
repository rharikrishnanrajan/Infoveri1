package com.legaldms.dmsbackend.web;

import com.legaldms.dmsbackend.security.AuthUser;
import com.legaldms.dmsbackend.service.CollaborationService;
import com.legaldms.dmsbackend.web.dto.CollaborationDtos;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class LegalHoldController {

    private final CollaborationService collaborationService;

    public LegalHoldController(CollaborationService collaborationService) {
        this.collaborationService = collaborationService;
    }

    @GetMapping("/legal-holds")
    @PreAuthorize("isAuthenticated()")
    public List<CollaborationDtos.LegalHoldResponse> listActive(@AuthenticationPrincipal AuthUser actor) {
        return collaborationService.listActiveLegalHolds(actor);
    }

    @PostMapping({"/documents/{documentId}/legal-hold", "/documents/{documentId}/legal-holds"})
    @PreAuthorize("isAuthenticated()")
    @ResponseStatus(HttpStatus.CREATED)
    public CollaborationDtos.LegalHoldResponse place(@AuthenticationPrincipal AuthUser actor,
                                                     @PathVariable UUID documentId,
                                                     @Valid @RequestBody CollaborationDtos.LegalHoldRequest request) {
        return collaborationService.placeLegalHold(actor, documentId, request);
    }

    @DeleteMapping("/documents/{documentId}/legal-hold")
    @PreAuthorize("isAuthenticated()")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void releaseDelete(@AuthenticationPrincipal AuthUser actor,
                              @PathVariable UUID documentId) {
        collaborationService.releaseLegalHold(actor, documentId);
    }

    @PostMapping("/documents/{documentId}/legal-holds/release")
    @PreAuthorize("isAuthenticated()")
    public CollaborationDtos.LegalHoldResponse release(@AuthenticationPrincipal AuthUser actor,
                                                       @PathVariable UUID documentId) {
        return collaborationService.releaseLegalHold(actor, documentId);
    }
}
