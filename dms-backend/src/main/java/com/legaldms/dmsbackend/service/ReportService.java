package com.legaldms.dmsbackend.service;

import com.legaldms.dmsbackend.audit.AuditActions;
import com.legaldms.dmsbackend.audit.AuditService;
import com.legaldms.dmsbackend.domain.AuditLog;
import com.legaldms.dmsbackend.domain.CaseFile;
import com.legaldms.dmsbackend.domain.Document;
import com.legaldms.dmsbackend.repository.AuditLogRepository;
import com.legaldms.dmsbackend.repository.CaseRepository;
import com.legaldms.dmsbackend.security.AccessPolicy;
import com.legaldms.dmsbackend.security.AuthUser;
import com.legaldms.dmsbackend.web.dto.AuditDtos;
import com.legaldms.dmsbackend.web.dto.ReportDtos;
import java.nio.charset.StandardCharsets;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReportService {

    private static final String CSV_HEADER =
            "id,occurred_at,user_id,user_email,action,entity_type,entity_id,case_id,details,ip_address,prev_hash,row_hash";

    private final AccessPolicy accessPolicy;
    private final JdbcTemplate jdbcTemplate;
    private final AuditService auditService;
    private final DocumentAccessService documentAccessService;
    private final DocumentMapper documentMapper;
    private final CollaborationService collaborationService;
    private final AuditLogRepository auditLogRepository;
    private final AuditQueryService auditQueryService;
    private final CaseRepository caseRepository;

    public ReportService(AccessPolicy accessPolicy, JdbcTemplate jdbcTemplate, AuditService auditService,
                         DocumentAccessService documentAccessService, DocumentMapper documentMapper,
                         CollaborationService collaborationService, AuditLogRepository auditLogRepository,
                         AuditQueryService auditQueryService, CaseRepository caseRepository) {
        this.accessPolicy = accessPolicy;
        this.jdbcTemplate = jdbcTemplate;
        this.auditService = auditService;
        this.documentAccessService = documentAccessService;
        this.documentMapper = documentMapper;
        this.collaborationService = collaborationService;
        this.auditLogRepository = auditLogRepository;
        this.auditQueryService = auditQueryService;
        this.caseRepository = caseRepository;
    }

    @Transactional
    public byte[] auditCsv(AuthUser actor, String from, String to) {
        requireReports(actor);
        Instant fromInstant = TimeRangeParser.parseStart(from);
        Instant toInstant = TimeRangeParser.parseEnd(to);
        AuditQueryService.validateRange(fromInstant, toInstant);

        StringBuilder sql = new StringBuilder("""
                select id, occurred_at, user_id, user_email, action, entity_type, entity_id, case_id,
                       details::text as details, host(ip_address) as ip_address, prev_hash, row_hash
                from audit_log
                where 1 = 1
                """);
        List<Object> params = new ArrayList<>();
        if (fromInstant != null) {
            sql.append(" and occurred_at >= ?");
            params.add(OffsetDateTime.ofInstant(fromInstant, java.time.ZoneOffset.UTC));
        }
        if (toInstant != null) {
            sql.append(" and occurred_at <= ?");
            params.add(OffsetDateTime.ofInstant(toInstant, java.time.ZoneOffset.UTC));
        }
        sql.append(" order by occurred_at asc, id asc");

        StringBuilder csv = new StringBuilder();
        csv.append(CSV_HEADER).append("\r\n");
        int[] rowCount = {0};
        jdbcTemplate.query(sql.toString(), rs -> {
            appendCsvRow(csv, toCsvRow(rs));
            rowCount[0]++;
        }, params.toArray());

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("reportType", "audit_csv");
        details.put("from", fromInstant == null ? null : fromInstant.toString());
        details.put("to", toInstant == null ? null : toInstant.toString());
        details.put("rowCount", rowCount[0]);
        auditService.log(actor, AuditActions.REPORT_GENERATED, "report", null, null, details);
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    @Transactional
    public ReportDtos.ChainOfCustodyResponse chainOfCustody(AuthUser actor, UUID documentId) {
        requireReports(actor);
        DocumentAccessService.DocumentContext context = documentAccessService.loadReadable(actor, documentId);
        Document document = context.document();
        CaseFile caseFile = caseRepository.findById(document.getCaseId()).orElse(null);
        List<AuditLog> auditLogs = auditLogRepository
                .findByEntityTypeAndEntityIdOrderByOccurredAtAscIdAsc("document", documentId);
        List<AuditDtos.AuditEntryResponse> auditTrail = auditLogs.stream()
                .map(auditQueryService::toEntry)
                .toList();
        Instant generatedAt = Instant.now();
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("reportType", "chain_of_custody");
        details.put("documentId", documentId);
        auditService.log(actor, AuditActions.REPORT_GENERATED, "document", documentId, document.getCaseId(), details);
        return new ReportDtos.ChainOfCustodyResponse(
                generatedAt,
                actor.id(),
                actor.email(),
                document.getCaseId(),
                caseFile == null ? null : caseFile.getCaseNumber(),
                caseFile == null ? null : caseFile.getTitle(),
                documentMapper.toFull(document),
                collaborationService.sharesForReport(documentId),
                collaborationService.commentsForReport(documentId),
                collaborationService.approvalsForReport(document),
                collaborationService.holdsForReport(documentId),
                auditTrail);
    }

    private void requireReports(AuthUser actor) {
        if (!accessPolicy.canViewReports(actor)) {
            throw new AccessDeniedException("Reports are restricted to ADMIN and AUDITOR roles");
        }
    }

    private static String[] toCsvRow(ResultSet rs) throws SQLException {
        OffsetDateTime occurredAt = rs.getObject("occurred_at", OffsetDateTime.class);
        UUID userId = rs.getObject("user_id", UUID.class);
        UUID entityId = rs.getObject("entity_id", UUID.class);
        UUID caseId = rs.getObject("case_id", UUID.class);
        return new String[] {
                rs.getObject("id").toString(),
                occurredAt == null ? "" : occurredAt.toInstant().toString(),
                userId == null ? "" : userId.toString(),
                rs.getString("user_email"),
                rs.getString("action"),
                rs.getString("entity_type"),
                entityId == null ? "" : entityId.toString(),
                caseId == null ? "" : caseId.toString(),
                rs.getString("details"),
                rs.getString("ip_address"),
                rs.getString("prev_hash"),
                rs.getString("row_hash")
        };
    }

    private static void appendCsvRow(StringBuilder csv, String[] fields) {
        for (int i = 0; i < fields.length; i++) {
            if (i > 0) {
                csv.append(',');
            }
            appendCsvField(csv, fields[i]);
        }
        csv.append("\r\n");
    }

    private static void appendCsvField(StringBuilder csv, String value) {
        if (value == null) {
            return;
        }
        boolean needsQuoting = value.indexOf(',') >= 0 || value.indexOf('"') >= 0
                || value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0;
        if (!needsQuoting) {
            csv.append(value);
            return;
        }
        csv.append('"');
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '"') {
                csv.append('"');
            }
            csv.append(c);
        }
        csv.append('"');
    }
}
