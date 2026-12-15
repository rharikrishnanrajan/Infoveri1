package com.legaldms.dmsbackend.web;

import com.legaldms.dmsbackend.domain.ClassificationLevel;
import com.legaldms.dmsbackend.domain.DocumentType;
import com.legaldms.dmsbackend.security.AuthUser;
import com.legaldms.dmsbackend.service.SearchService;
import com.legaldms.dmsbackend.web.dto.PageResponse;
import com.legaldms.dmsbackend.web.dto.SearchDtos;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/search")
@Validated
public class SearchController {

    private final SearchService searchService;

    public SearchController(SearchService searchService) {
        this.searchService = searchService;
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public PageResponse<SearchDtos.SearchResultResponse> search(
            @AuthenticationPrincipal AuthUser actor,
            @RequestParam @NotBlank @Size(max = 500) String q,
            @RequestParam(required = false) UUID caseId,
            @RequestParam(required = false) DocumentType type,
            @RequestParam(required = false) ClassificationLevel classification,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return searchService.search(actor, q, caseId, type, classification, from, to, page, size);
    }
}
