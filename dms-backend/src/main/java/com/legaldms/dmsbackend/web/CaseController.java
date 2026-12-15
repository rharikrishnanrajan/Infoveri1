package com.legaldms.dmsbackend.web;

import com.legaldms.dmsbackend.domain.CaseStatus;
import com.legaldms.dmsbackend.security.AuthUser;
import com.legaldms.dmsbackend.service.CaseService;
import com.legaldms.dmsbackend.web.dto.CaseDtos;
import com.legaldms.dmsbackend.web.dto.PageResponse;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/cases")
public class CaseController {

    private final CaseService caseService;

    public CaseController(CaseService caseService) {
        this.caseService = caseService;
    }

    @PostMapping
    @PreAuthorize("@accessPolicy.canCreateCase(principal)")
    @ResponseStatus(HttpStatus.CREATED)
    public CaseDtos.CaseResponse create(@AuthenticationPrincipal AuthUser actor,
                                        @Valid @RequestBody CaseDtos.CreateCaseRequest request) {
        return caseService.create(actor, request);
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public PageResponse<CaseDtos.CaseResponse> list(
            @AuthenticationPrincipal AuthUser actor,
            @RequestParam(required = false) CaseStatus status,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return caseService.list(actor, status, q, page, size);
    }

    @GetMapping("/{caseId}")
    @PreAuthorize("isAuthenticated()")
    public CaseDtos.CaseResponse get(@AuthenticationPrincipal AuthUser actor, @PathVariable UUID caseId) {
        return caseService.get(actor, caseId);
    }

    @RequestMapping(value = "/{caseId}", method = {RequestMethod.PATCH, RequestMethod.PUT})
    @PreAuthorize("isAuthenticated()")
    public CaseDtos.CaseResponse update(@AuthenticationPrincipal AuthUser actor, @PathVariable UUID caseId,
                                        @Valid @RequestBody CaseDtos.UpdateCaseRequest request) {
        return caseService.update(actor, caseId, request);
    }

    @PatchMapping("/{caseId}/status")
    @PreAuthorize("isAuthenticated()")
    public CaseDtos.CaseResponse changeStatus(@AuthenticationPrincipal AuthUser actor, @PathVariable UUID caseId,
                                              @Valid @RequestBody CaseDtos.ChangeCaseStatusRequest request) {
        return caseService.changeStatus(actor, caseId, request);
    }

    @GetMapping("/{caseId}/members")
    @PreAuthorize("isAuthenticated()")
    public PageResponse<CaseDtos.CaseMemberResponse> listMembers(
            @AuthenticationPrincipal AuthUser actor,
            @PathVariable UUID caseId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return caseService.listMembers(actor, caseId, page, size);
    }

    @PostMapping("/{caseId}/members")
    @PreAuthorize("isAuthenticated()")
    @ResponseStatus(HttpStatus.CREATED)
    public CaseDtos.CaseMemberResponse addMember(@AuthenticationPrincipal AuthUser actor, @PathVariable UUID caseId,
                                                 @Valid @RequestBody CaseDtos.AddMemberRequest request) {
        return caseService.addMember(actor, caseId, request);
    }

    @PutMapping("/{caseId}/members/{userId}")
    @PreAuthorize("isAuthenticated()")
    public CaseDtos.CaseMemberResponse updateMember(@AuthenticationPrincipal AuthUser actor,
                                                    @PathVariable UUID caseId, @PathVariable UUID userId,
                                                    @Valid @RequestBody CaseDtos.UpdateMemberAccessRequest request) {
        return caseService.updateMember(actor, caseId, userId, request);
    }

    @DeleteMapping("/{caseId}/members/{userId}")
    @PreAuthorize("isAuthenticated()")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeMember(@AuthenticationPrincipal AuthUser actor, @PathVariable UUID caseId,
                             @PathVariable UUID userId) {
        caseService.removeMember(actor, caseId, userId);
    }
}
