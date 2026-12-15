package com.legaldms.dmsbackend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.legaldms.dmsbackend.security.AccessPolicy;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class AuditQueryServiceTest {

    private final AuditQueryService service = new AuditQueryService(
            null, null, JsonMapper.builder().build(), new AccessPolicy());

    @Test
    void parsesPlainJsonObjectDetails() {
        Map<String, Object> details = service.parseDetails("{\"documentId\":\"abc\",\"sha256\":\"deadbeef\"}");
        assertEquals("abc", details.get("documentId"));
        assertEquals("deadbeef", details.get("sha256"));
    }

    @Test
    void parsesDetailsWrappedInAJsonString() {
        Map<String, Object> details = service.parseDetails("\"{\\\"documentId\\\":\\\"abc\\\",\\\"matches\\\":true}\"");
        assertEquals("abc", details.get("documentId"));
        assertEquals(true, details.get("matches"));
    }

    @Test
    void handlesNullBlankAndMalformedDetailsWithoutFailing() {
        assertTrue(service.parseDetails(null).isEmpty());
        assertTrue(service.parseDetails("   ").isEmpty());
        Map<String, Object> malformed = service.parseDetails("not json");
        assertEquals(true, malformed.get("unparsed"));
        Map<String, Object> array = service.parseDetails("[1,2,3]");
        assertEquals(true, array.get("unparsed"));
    }
}
