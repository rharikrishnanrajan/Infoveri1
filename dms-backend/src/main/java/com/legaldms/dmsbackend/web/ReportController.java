package com.legaldms.dmsbackend.web;

import com.legaldms.dmsbackend.security.AuthUser;
import com.legaldms.dmsbackend.service.ReportService;
import com.legaldms.dmsbackend.web.dto.ReportDtos;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reports")
@PreAuthorize("@accessPolicy.canViewReports(principal)")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/audit.csv")
    public ResponseEntity<byte[]> auditCsv(
            @AuthenticationPrincipal AuthUser actor,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to) {
        byte[] csv = reportService.auditCsv(actor, from, to);
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename("audit-report.csv", StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(csv);
    }

    @GetMapping("/documents/{documentId}/chain-of-custody")
    public ReportDtos.ChainOfCustodyResponse chainOfCustody(@AuthenticationPrincipal AuthUser actor,
                                                            @PathVariable UUID documentId) {
        return reportService.chainOfCustody(actor, documentId);
    }
}
