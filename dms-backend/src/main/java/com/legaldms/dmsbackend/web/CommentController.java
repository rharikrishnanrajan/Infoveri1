package com.legaldms.dmsbackend.web;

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
@RequestMapping("/api/documents/{documentId}/comments")
public class CommentController {

    private final CollaborationService collaborationService;

    public CommentController(CollaborationService collaborationService) {
        this.collaborationService = collaborationService;
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public PageResponse<CollaborationDtos.CommentResponse> list(
            @AuthenticationPrincipal AuthUser actor,
            @PathVariable UUID documentId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return collaborationService.listComments(actor, documentId, page, size);
    }

    @PostMapping
    @PreAuthorize("isAuthenticated()")
    @ResponseStatus(HttpStatus.CREATED)
    public CollaborationDtos.CommentResponse add(@AuthenticationPrincipal AuthUser actor,
                                                 @PathVariable UUID documentId,
                                                 @Valid @RequestBody CollaborationDtos.CommentRequest request) {
        return collaborationService.addComment(actor, documentId, request);
    }
}
