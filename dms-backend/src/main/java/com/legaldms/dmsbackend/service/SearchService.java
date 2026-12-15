package com.legaldms.dmsbackend.service;

import com.legaldms.dmsbackend.domain.ApprovalStatus;
import com.legaldms.dmsbackend.domain.ClassificationLevel;
import com.legaldms.dmsbackend.domain.DocumentType;
import com.legaldms.dmsbackend.security.AuthUser;
import com.legaldms.dmsbackend.web.ApiException;
import com.legaldms.dmsbackend.web.dto.PageResponse;
import com.legaldms.dmsbackend.web.dto.SearchDtos;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Service
public class SearchService {

    private static final TypeReference<List<String>> TAGS_TYPE = new TypeReference<>() {
    };

    private final EntityManager entityManager;
    private final AccessScopeService accessScopeService;
    private final JsonMapper jsonMapper;

    public SearchService(EntityManager entityManager, AccessScopeService accessScopeService, JsonMapper jsonMapper) {
        this.entityManager = entityManager;
        this.accessScopeService = accessScopeService;
        this.jsonMapper = jsonMapper;
    }

    @Transactional(readOnly = true)
    public PageResponse<SearchDtos.SearchResultResponse> search(AuthUser actor, String q, UUID caseId,
                                                                DocumentType type,
                                                                ClassificationLevel classification, String from,
                                                                String to, int page, int size) {
        if (q == null || q.isBlank()) {
            throw ApiException.badRequest("Search query is required");
        }
        String queryText = q.trim();
        if (queryText.length() > 500) {
            throw ApiException.badRequest("Search query is too long");
        }
        Instant fromInstant = TimeRangeParser.parseStart(from);
        Instant toInstant = TimeRangeParser.parseEnd(to);
        AuditQueryService.validateRange(fromInstant, toInstant);
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);

        AccessScopeService.AccessScope scope = accessScopeService.resolve(actor);
        Map<String, Object> params = new HashMap<>();
        StringBuilder where = new StringBuilder();
        where.append("""
                 from documents d
                 join cases c on c.id = d.case_id
                 where (
                   websearch_to_tsquery('english', :q) @@ d.search_vector
                   or exists (
                     select 1 from unnest(coalesce(d.tags, '{}'::text[])) as tag
                     where strpos(lower(tag), lower(:q)) > 0
                   )
                 )
                """);
        params.put("q", queryText);
        if (caseId != null) {
            where.append(" and d.case_id = :caseId");
            params.put("caseId", caseId);
        }
        if (type != null) {
            where.append(" and d.doc_type = cast(:type as document_type)");
            params.put("type", type.name());
        }
        if (classification != null) {
            where.append(" and d.classification = cast(:classification as classification_level)");
            params.put("classification", classification.name());
        }
        if (fromInstant != null) {
            where.append(" and d.created_at >= :fromInstant");
            params.put("fromInstant", OffsetDateTime.ofInstant(fromInstant, ZoneOffset.UTC));
        }
        if (toInstant != null) {
            where.append(" and d.created_at <= :toInstant");
            params.put("toInstant", OffsetDateTime.ofInstant(toInstant, ZoneOffset.UTC));
        }
        if (!scope.fullVisibility()) {
            List<String> accessClauses = new ArrayList<>();
            if (!scope.fullAccessCaseIds().isEmpty()) {
                accessClauses.add("d.case_id in (:fullCaseIds)");
                params.put("fullCaseIds", scope.fullAccessCaseIds());
            }
            if (!scope.limitedCaseIds().isEmpty()) {
                accessClauses.add("(d.case_id in (:limitedCaseIds) and d.classification <> cast('SECRET' as classification_level))");
                params.put("limitedCaseIds", scope.limitedCaseIds());
            }
            if (!scope.sharedDocumentIds().isEmpty()) {
                accessClauses.add("d.id in (:sharedDocIds)");
                params.put("sharedDocIds", scope.sharedDocumentIds());
            }
            if (accessClauses.isEmpty()) {
                return PageResponse.of(List.of(), safePage, safeSize, 0);
            }
            where.append(" and (").append(String.join(" or ", accessClauses)).append(")");
        }

        String select = """
                select d.id as document_id, d.case_id as case_id, c.case_number as case_number,
                       d.title as title, d.doc_type::text as doc_type, d.classification::text as classification,
                       coalesce(array_to_json(d.tags), '[]'::json)::text as tags_json,
                       d.approval_status::text as approval_status, d.current_version_id as current_version_id,
                       d.created_at as created_at, d.updated_at as updated_at,
                       ts_rank(d.search_vector, websearch_to_tsquery('english', :q))::float8 as rank,
                       ts_headline('english', coalesce(d.title, '') || ' ' || coalesce(d.extracted_text, ''),
                                   websearch_to_tsquery('english', :q),
                                   'MaxWords=35, MinWords=15, ShortWord=3, HighlightAll=false') as snippet
                """;
        String orderAndPage = " order by rank desc, d.updated_at desc, d.id";

        Query dataQuery = entityManager.createNativeQuery(select + where + orderAndPage);
        Query countQuery = entityManager.createNativeQuery("select count(*)" + where);
        bindParams(dataQuery, params);
        bindParams(countQuery, params);
        dataQuery.setFirstResult(safePage * safeSize);
        dataQuery.setMaxResults(safeSize);

        long total = ((Number) countQuery.getSingleResult()).longValue();
        @SuppressWarnings("unchecked")
        List<Object[]> rows = dataQuery.getResultList();
        List<SearchDtos.SearchResultResponse> results = new ArrayList<>(rows.size());
        for (Object[] row : rows) {
            results.add(toResult(row));
        }
        return PageResponse.of(results, safePage, safeSize, total);
    }

    private SearchDtos.SearchResultResponse toResult(Object[] row) {
        UUID documentId = (UUID) row[0];
        UUID caseId = (UUID) row[1];
        String caseNumber = (String) row[2];
        String title = (String) row[3];
        DocumentType docType = DocumentType.valueOf((String) row[4]);
        ClassificationLevel classification = ClassificationLevel.valueOf((String) row[5]);
        List<String> tags = parseTags((String) row[6]);
        ApprovalStatus approvalStatus = ApprovalStatus.valueOf((String) row[7]);
        UUID currentVersionId = (UUID) row[8];
        Instant createdAt = toInstant(row[9]);
        Instant updatedAt = toInstant(row[10]);
        double rank = row[11] == null ? 0.0 : ((Number) row[11]).doubleValue();
        String snippet = (String) row[12];
        return new SearchDtos.SearchResultResponse(documentId, caseId, caseNumber, title, docType, classification,
                tags, approvalStatus, currentVersionId, createdAt, updatedAt, rank, snippet);
    }

    private List<String> parseTags(String tagsJson) {
        if (tagsJson == null || tagsJson.isBlank()) {
            return List.of();
        }
        try {
            List<String> tags = jsonMapper.readValue(tagsJson, TAGS_TYPE);
            return tags == null ? List.of() : tags;
        } catch (RuntimeException ex) {
            return List.of();
        }
    }

    private static Instant toInstant(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Instant instant) {
            return instant;
        }
        if (value instanceof OffsetDateTime offsetDateTime) {
            return offsetDateTime.toInstant();
        }
        if (value instanceof Timestamp timestamp) {
            return timestamp.toInstant();
        }
        throw new IllegalStateException("Unsupported timestamp type: " + value.getClass().getName());
    }

    private static void bindParams(Query query, Map<String, Object> params) {
        for (Map.Entry<String, Object> entry : params.entrySet()) {
            Object value = entry.getValue();
            if (value instanceof Collection<?> collection) {
                query.setParameter(entry.getKey(), collection);
            } else {
                query.setParameter(entry.getKey(), value);
            }
        }
    }
}
