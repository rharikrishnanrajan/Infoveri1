package com.legaldms.dmsbackend.web;

import com.legaldms.dmsbackend.security.AuthUser;
import com.legaldms.dmsbackend.service.DocumentService;
import com.legaldms.dmsbackend.service.ReportService;
import com.legaldms.dmsbackend.web.dto.CollaborationDtos;
import com.legaldms.dmsbackend.web.dto.DocumentDtos;
import com.legaldms.dmsbackend.web.dto.PageResponse;
import com.legaldms.dmsbackend.web.dto.ReportDtos;
import jakarta.validation.Valid;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

@RestController
@RequestMapping("/api")
public class DocumentController {

    private final DocumentService documentService;
    private final ReportService reportService;

    public DocumentController(DocumentService documentService, ReportService reportService) {
        this.documentService = documentService;
        this.reportService = reportService;
    }

    @PostMapping(value = "/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("isAuthenticated()")
    @ResponseStatus(HttpStatus.CREATED)
    public DocumentDtos.DocumentResponse createDocumentFromMetadata(
            @AuthenticationPrincipal AuthUser actor,
            @RequestPart("metadata") @Valid DocumentDtos.CreateDocumentMetadata metadata,
            @RequestPart("file") MultipartFile file) {
        DocumentDtos.CreateDocumentForm form = new DocumentDtos.CreateDocumentForm(
                metadata.title(),
                metadata.docType(),
                metadata.classification(),
                metadata.tags(),
                metadata.retentionPolicyId());
        return documentService.createDocument(actor, metadata.caseId(), form, file);
    }

    @PostMapping(value = "/cases/{caseId}/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("isAuthenticated()")
    @ResponseStatus(HttpStatus.CREATED)
    public DocumentDtos.DocumentResponse createDocument(
            @AuthenticationPrincipal AuthUser actor,
            @PathVariable UUID caseId,
            @Valid @ModelAttribute DocumentDtos.CreateDocumentForm form,
            @RequestParam("file") MultipartFile file) {
        return documentService.createDocument(actor, caseId, form, file);
    }

    @GetMapping("/cases/{caseId}/documents")
    @PreAuthorize("isAuthenticated()")
    public PageResponse<DocumentDtos.DocumentListItemResponse> listByCase(
            @AuthenticationPrincipal AuthUser actor,
            @PathVariable UUID caseId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return documentService.listByCase(actor, caseId, page, size);
    }

    @GetMapping("/documents/{documentId}")
    @PreAuthorize("isAuthenticated()")
    public DocumentDtos.DocumentResponse get(@AuthenticationPrincipal AuthUser actor,
                                             @PathVariable UUID documentId) {
        return documentService.get(actor, documentId);
    }

    @RequestMapping(value = "/documents/{documentId}", method = {RequestMethod.PATCH, RequestMethod.PUT})
    @PreAuthorize("isAuthenticated()")
    public DocumentDtos.DocumentResponse update(@AuthenticationPrincipal AuthUser actor,
                                                @PathVariable UUID documentId,
                                                @Valid @RequestBody DocumentDtos.UpdateDocumentRequest request) {
        return documentService.update(actor, documentId, request);
    }

    @GetMapping("/documents/{documentId}/versions")
    @PreAuthorize("isAuthenticated()")
    public PageResponse<DocumentDtos.VersionResponse> listVersions(
            @AuthenticationPrincipal AuthUser actor,
            @PathVariable UUID documentId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return documentService.listVersions(actor, documentId, page, size);
    }

    @PostMapping(value = "/documents/{documentId}/versions", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("isAuthenticated()")
    @ResponseStatus(HttpStatus.CREATED)
    public DocumentDtos.VersionResponse uploadVersion(
            @AuthenticationPrincipal AuthUser actor,
            @PathVariable UUID documentId,
            @RequestParam("file") MultipartFile file) {
        return documentService.uploadVersion(actor, documentId, file);
    }

    @GetMapping("/documents/{documentId}/versions/{versionId}/download")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<StreamingResponseBody> download(@AuthenticationPrincipal AuthUser actor,
                                                         @PathVariable UUID documentId,
                                                         @PathVariable UUID versionId) {
        DocumentService.DownloadStream download = documentService.download(actor, documentId, versionId);
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(download.version().getFileName(), StandardCharsets.UTF_8)
                .build();
        StreamingResponseBody body = outputStream -> {
            try (InputStream in = download.inputStream()) {
                in.transferTo(outputStream);
            }
        };
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(download.version().getMimeType()))
                .contentLength(download.version().getSizeBytes())
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(body);
    }

    @RequestMapping(value = "/documents/{documentId}/versions/{versionId}/verify",
            method = {RequestMethod.GET, RequestMethod.POST})
    @PreAuthorize("isAuthenticated()")
    public DocumentDtos.VerifyIntegrityResponse verifyIntegrity(@AuthenticationPrincipal AuthUser actor,
                                                                @PathVariable UUID documentId,
                                                                @PathVariable UUID versionId) {
        return documentService.verifyIntegrity(actor, documentId, versionId);
    }

    @PostMapping("/documents/{documentId}/versions/{versionId}/signature")
    @PreAuthorize("isAuthenticated()")
    public DocumentDtos.VersionResponse signVersion(@AuthenticationPrincipal AuthUser actor,
                                                    @PathVariable UUID documentId,
                                                    @PathVariable UUID versionId,
                                                    @Valid @RequestBody DocumentDtos.SignVersionRequest request) {
        return documentService.signVersion(actor, documentId, versionId, request);
    }

    @org.springframework.web.bind.annotation.PutMapping("/documents/{documentId}/retention-policy")
    @PreAuthorize("isAuthenticated()")
    public DocumentDtos.DocumentResponse assignRetentionPolicy(
            @AuthenticationPrincipal AuthUser actor,
            @PathVariable UUID documentId,
            @Valid @RequestBody CollaborationDtos.RetentionPolicyAssignmentRequest request) {
        return documentService.update(actor, documentId,
                new DocumentDtos.UpdateDocumentRequest(null, null, null, null, request.policyId()));
    }

    @GetMapping("/documents/{documentId}/chain-of-custody")
    @PreAuthorize("isAuthenticated()")
    public ReportDtos.ChainOfCustodyResponse chainOfCustody(@AuthenticationPrincipal AuthUser actor,
                                                            @PathVariable UUID documentId) {
        return reportService.chainOfCustody(actor, documentId);
    }
}
