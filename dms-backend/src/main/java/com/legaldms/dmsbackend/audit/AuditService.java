package com.legaldms.dmsbackend.audit;

import com.legaldms.dmsbackend.security.AuthUser;
import jakarta.servlet.http.HttpServletRequest;
import java.net.InetAddress;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import tools.jackson.databind.json.JsonMapper;

/**
 * Writes append-only audit rows. Uses JdbcTemplate directly and deliberately
 * omits id, prev_hash and row_hash so the database trigger computes them.
 */
@Service
public class AuditService {

    private static final Logger log = LoggerFactory.getLogger(AuditService.class);
    private static final Pattern IPV4 = Pattern.compile("^\\d{1,3}(\\.\\d{1,3}){3}$");
    private static final Pattern IPV6 = Pattern.compile("^[0-9a-fA-F:]+$");

    private final JdbcTemplate jdbcTemplate;
    private final JsonMapper jsonMapper;
    private final SecurityMetrics securityMetrics;

    public AuditService(JdbcTemplate jdbcTemplate, JsonMapper jsonMapper,
                        ObjectProvider<SecurityMetrics> securityMetricsProvider) {
        this.jdbcTemplate = jdbcTemplate;
        this.jsonMapper = jsonMapper;
        this.securityMetrics = securityMetricsProvider.getIfAvailable();
    }

    public void log(AuthUser actor, String action, String entityType, UUID entityId, UUID caseId,
                    Map<String, Object> details) {
        log(actor == null ? null : actor.id(), actor == null ? null : actor.email(), action, entityType, entityId,
                caseId, details);
    }

    public void log(UUID userId, String userEmail, String action, String entityType, UUID entityId, UUID caseId,
                    Map<String, Object> details) {
        Map<String, Object> safeDetails = details == null ? Map.of() : new LinkedHashMap<>(details);
        String detailsJson = jsonMapper.writeValueAsString(safeDetails);
        String ip = currentClientIp();
        if (AuditActions.ACCESS_DENIED.equals(action) && securityMetrics != null) {
            securityMetrics.recordAccessDenial();
        }
        try {
            jdbcTemplate.update("""
                    insert into audit_log (user_id, user_email, action, entity_type, entity_id, case_id, details, ip_address)
                    values (?,?,?,?,?,?,?::jsonb,?::inet)
                    """, userId, userEmail, action, entityType, entityId, caseId, detailsJson, ip);
        } catch (RuntimeException ex) {
            // Never let an audit failure leak details or crash security flows silently.
            log.error("Failed to write audit entry for action {}", action);
            throw ex;
        }
    }

    public void logDeniedAccess(AuthUser actor, UUID caseId, UUID documentId, String attemptedAction) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("attemptedAction", attemptedAction);
        details.put("documentId", documentId);
        details.put("method", currentRequestMethod());
        details.put("path", currentRequestPath());
        String entityType = documentId != null ? "document" : "case";
        UUID entityId = documentId != null ? documentId : caseId;
        log(actor, AuditActions.ACCESS_DENIED, entityType, entityId, caseId, details);
    }

    private String currentClientIp() {
        HttpServletRequest request = currentRequest();
        if (request == null) {
            return null;
        }
        String candidate = null;
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            candidate = forwarded.split(",")[0].trim();
        }
        if (candidate == null || candidate.isBlank()) {
            candidate = request.getRemoteAddr();
        }
        return sanitizeIp(candidate);
    }

    private String sanitizeIp(String candidate) {
        if (candidate == null) {
            return null;
        }
        String value = candidate.trim();
        int zone = value.indexOf('%');
        if (zone >= 0) {
            value = value.substring(0, zone);
        }
        if (value.isEmpty() || value.length() > 45) {
            return null;
        }
        if (!IPV4.matcher(value).matches() && !(value.contains(":") && IPV6.matcher(value).matches())) {
            return null;
        }
        try {
            InetAddress.getByName(value);
            return value;
        } catch (Exception ex) {
            return null;
        }
    }

    private HttpServletRequest currentRequest() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (attributes instanceof ServletRequestAttributes servletRequestAttributes) {
            return servletRequestAttributes.getRequest();
        }
        return null;
    }

    private String currentRequestMethod() {
        HttpServletRequest request = currentRequest();
        return request == null ? null : request.getMethod();
    }

    private String currentRequestPath() {
        HttpServletRequest request = currentRequest();
        return request == null ? null : request.getRequestURI();
    }
}
