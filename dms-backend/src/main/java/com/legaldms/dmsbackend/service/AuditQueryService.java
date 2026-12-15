package com.legaldms.dmsbackend.service;

import com.legaldms.dmsbackend.domain.AuditLog;
import com.legaldms.dmsbackend.repository.AuditLogRepository;
import com.legaldms.dmsbackend.security.AccessPolicy;
import com.legaldms.dmsbackend.security.AuthUser;
import com.legaldms.dmsbackend.web.ApiException;
import com.legaldms.dmsbackend.web.dto.AuditDtos;
import com.legaldms.dmsbackend.web.dto.PageResponse;
import jakarta.persistence.criteria.Predicate;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Service
public class AuditQueryService {

    private static final TypeReference<Map<String, Object>> DETAILS_TYPE = new TypeReference<>() {
    };

    private final AuditLogRepository auditLogRepository;
    private final JdbcTemplate jdbcTemplate;
    private final JsonMapper jsonMapper;
    private final AccessPolicy accessPolicy;

    public AuditQueryService(AuditLogRepository auditLogRepository, JdbcTemplate jdbcTemplate,
                             JsonMapper jsonMapper, AccessPolicy accessPolicy) {
        this.auditLogRepository = auditLogRepository;
        this.jdbcTemplate = jdbcTemplate;
        this.jsonMapper = jsonMapper;
        this.accessPolicy = accessPolicy;
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditDtos.AuditEntryResponse> list(AuthUser actor, String user, UUID userId, String action,
                                                           UUID caseId, UUID entityId, String from, String to,
                                                           int page, int size) {
        requireViewAudit(actor);
        Instant fromInstant = TimeRangeParser.parseStart(from);
        Instant toInstant = TimeRangeParser.parseEnd(to);
        validateRange(fromInstant, toInstant);
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 200);
        Specification<AuditLog> spec = filterSpec(user, userId, action, caseId, entityId, fromInstant, toInstant);
        Page<AuditLog> entries = auditLogRepository.findAll(spec,
                PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "occurredAt")
                        .and(Sort.by(Sort.Direction.DESC, "id"))));
        return PageResponse.from(entries, this::toEntry);
    }

    public List<AuditDtos.AuditEntryResponse> recentForDashboard(AuthUser actor, int limit) {
        int safeLimit = Math.min(Math.max(1, limit), 50);
        PageRequest pageable = PageRequest.of(0, safeLimit, Sort.by(Sort.Direction.DESC, "occurredAt")
                .and(Sort.by(Sort.Direction.DESC, "id")));
        Page<AuditLog> entries;
        if (accessPolicy.canViewAudit(actor)) {
            entries = auditLogRepository.findAll(pageable);
        } else {
            Specification<AuditLog> own = (root, query, cb) -> cb.equal(root.get("userId"), actor.id());
            entries = auditLogRepository.findAll(own, pageable);
        }
        return entries.getContent().stream().map(this::toEntry).toList();
    }

    @Transactional(readOnly = true)
    public AuditDtos.AuditVerifyResponse verifyChain(AuthUser actor) {
        requireViewAudit(actor);
        List<AuditDtos.AuditVerifyResponse> results = jdbcTemplate.query(
                "select is_valid, first_broken_id from public.verify_audit_chain()",
                (rs, rowNum) -> new AuditDtos.AuditVerifyResponse(
                        rs.getBoolean("is_valid"),
                        rs.getObject("first_broken_id") == null ? null : rs.getLong("first_broken_id")));
        if (results.isEmpty()) {
            throw ApiException.internal("Audit verification returned no result");
        }
        return results.get(0);
    }

    public AuditDtos.AuditEntryResponse toEntry(AuditLog log) {
        return new AuditDtos.AuditEntryResponse(
                log.getId(),
                log.getOccurredAt(),
                log.getUserId(),
                log.getUserEmail(),
                log.getAction(),
                log.getEntityType(),
                log.getEntityId(),
                log.getCaseId(),
                parseDetails(log.getDetails()),
                log.getIpAddress(),
                log.getPrevHash(),
                log.getRowHash());
    }

    Map<String, Object> parseDetails(String details) {
        if (details == null || details.isBlank()) {
            return Map.of();
        }
        try {
            Map<String, Object> parsed = jsonMapper.readValue(details, DETAILS_TYPE);
            return parsed == null ? Map.of() : parsed;
        } catch (RuntimeException ex) {
            // Hibernate may hand back a JSON string value whose content is the
            // serialized object ("{\"key\":\"value\"}"); unwrap it once.
            try {
                String unwrapped = jsonMapper.readValue(details, String.class);
                if (unwrapped != null && !unwrapped.equals(details)) {
                    Map<String, Object> parsed = jsonMapper.readValue(unwrapped, DETAILS_TYPE);
                    if (parsed != null) {
                        return parsed;
                    }
                }
            } catch (RuntimeException ignored) {
                // Fall through to the marker below.
            }
            Map<String, Object> fallback = new LinkedHashMap<>();
            fallback.put("unparsed", true);
            return fallback;
        }
    }

    private void requireViewAudit(AuthUser actor) {
        if (!accessPolicy.canViewAudit(actor)) {
            throw new AccessDeniedException("Audit access is restricted to ADMIN and AUDITOR roles");
        }
    }

    static void validateRange(Instant from, Instant to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw ApiException.badRequest("The start of the date range must be before the end");
        }
    }

    static Specification<AuditLog> filterSpec(String user, UUID userId, String action, UUID caseId, UUID entityId,
                                              Instant from, Instant to) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            UUID parsedUserId = userId;
            String emailFilter = null;
            if (user != null && !user.isBlank()) {
                String trimmed = user.trim();
                try {
                    UUID parsed = UUID.fromString(trimmed);
                    if (parsedUserId == null) {
                        parsedUserId = parsed;
                    }
                } catch (IllegalArgumentException ex) {
                    emailFilter = "%" + trimmed.toLowerCase(Locale.ROOT) + "%";
                }
            }
            if (parsedUserId != null) {
                predicates.add(cb.equal(root.get("userId"), parsedUserId));
            }
            if (emailFilter != null) {
                predicates.add(cb.like(cb.lower(root.get("userEmail")), emailFilter));
            }
            if (action != null && !action.isBlank()) {
                predicates.add(cb.equal(cb.upper(root.get("action")), action.trim().toUpperCase(Locale.ROOT)));
            }
            if (caseId != null) {
                predicates.add(cb.equal(root.get("caseId"), caseId));
            }
            if (entityId != null) {
                predicates.add(cb.equal(root.get("entityId"), entityId));
            }
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("occurredAt"), from));
            }
            if (to != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("occurredAt"), to));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
