package com.legaldms.dmsbackend.web;

import com.legaldms.dmsbackend.security.AuthUser;
import com.legaldms.dmsbackend.service.CollaborationService;
import com.legaldms.dmsbackend.web.dto.CollaborationDtos;
import com.legaldms.dmsbackend.web.dto.PageResponse;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class ShareController {

    private final CollaborationService collaborationService;

    public ShareController(CollaborationService collaborationService) {
        this.collaborationService = collaborationService;
    }

    @PostMapping("/documents/{documentId}/shares")
    @PreAuthorize("isAuthenticated()")
    @ResponseStatus(HttpStatus.CREATED)
    public CollaborationDtos.ShareResponse createShare(@AuthenticationPrincipal AuthUser actor,
                                                       @PathVariable UUID documentId,
                                                       @Valid @RequestBody CollaborationDtos.ShareRequest request) {
        return collaborationService.createShare(actor, documentId, request);
    }

    @GetMapping("/documents/{documentId}/shares")
    @PreAuthorize("isAuthenticated()")
    public List<CollaborationDtos.ShareResponse> listDocumentShares(@AuthenticationPrincipal AuthUser actor,
                                                                   @PathVariable UUID documentId) {
        return collaborationService.listDocumentShares(actor, documentId);
    }

    @GetMapping({"/shares/with-me", "/shares/shared-with-me"})
    @PreAuthorize("isAuthenticated()")
    public PageResponse<CollaborationDtos.SharedWithMeResponse> sharedWithMe(
            @AuthenticationPrincipal AuthUser actor,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return collaborationService.listSharedWithMe(actor, page, size);
    }

    @DeleteMapping("/documents/{documentId}/shares/{shareId}")
    @PreAuthorize("isAuthenticated()")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revokeDocumentShare(@AuthenticationPrincipal AuthUser actor,
                                    @PathVariable UUID documentId,
                                    @PathVariable UUID shareId) {
        collaborationService.revokeShare(actor, shareId);
    }

    @DeleteMapping("/shares/{shareId}")
    @PreAuthorize("isAuthenticated()")
    public CollaborationDtos.ShareResponse revokeShare(@AuthenticationPrincipal AuthUser actor,
                                                       @PathVariable UUID shareId) {
        return collaborationService.revokeShare(actor, shareId);
    }
}
