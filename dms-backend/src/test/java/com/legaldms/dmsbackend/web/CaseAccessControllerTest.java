package com.legaldms.dmsbackend.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.legaldms.dmsbackend.audit.AuditService;
import com.legaldms.dmsbackend.config.CorsProperties;
import com.legaldms.dmsbackend.config.SecurityConfig;
import com.legaldms.dmsbackend.domain.CaseFile;
import com.legaldms.dmsbackend.domain.CaseStatus;
import com.legaldms.dmsbackend.domain.ClassificationLevel;
import com.legaldms.dmsbackend.domain.User;
import com.legaldms.dmsbackend.domain.UserRole;
import com.legaldms.dmsbackend.domain.UserStatus;
import com.legaldms.dmsbackend.repository.CaseMemberRepository;
import com.legaldms.dmsbackend.repository.CaseRepository;
import com.legaldms.dmsbackend.repository.DocumentRepository;
import com.legaldms.dmsbackend.repository.UserRepository;
import com.legaldms.dmsbackend.security.AccessPolicy;
import com.legaldms.dmsbackend.security.AuthUser;
import com.legaldms.dmsbackend.security.JwtAuthenticationFilter;
import com.legaldms.dmsbackend.security.JwtClaims;
import com.legaldms.dmsbackend.security.JwtService;
import com.legaldms.dmsbackend.security.RestAccessDeniedHandler;
import com.legaldms.dmsbackend.security.RestAuthenticationEntryPoint;
import com.legaldms.dmsbackend.service.AccessScopeService;
import com.legaldms.dmsbackend.service.CaseAccessService;
import com.legaldms.dmsbackend.service.CaseService;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = CaseController.class)
@Import({
        SecurityConfig.class,
        JwtAuthenticationFilter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        CaseService.class,
        CaseAccessService.class,
        AccessPolicy.class,
        CaseAccessControllerTest.TestConfig.class
})
@TestPropertySource(properties = {"app.swagger.enabled=false"})
class CaseAccessControllerTest {

    private static final String TOKEN = "test.jwt.token";

    @TestConfiguration(proxyBeanMethods = false)
    static class TestConfig {
        @Bean
        CorsProperties corsProperties() {
            return new CorsProperties(List.of("http://localhost:5173"));
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private DocumentRepository documentRepository;

    @MockitoBean
    private CaseRepository caseRepository;

    @MockitoBean
    private CaseMemberRepository caseMemberRepository;

    @MockitoBean
    private AccessScopeService accessScopeService;

    @MockitoBean
    private AuditService auditService;

    private static AuthUser actor() {
        return new AuthUser(UUID.randomUUID(), "officer@example.test", "Officer", UserRole.INVESTIGATING_OFFICER);
    }

    private static User activeUser(AuthUser actor) {
        User user = new User();
        user.setId(actor.id());
        user.setEmail(actor.email());
        user.setFullName(actor.fullName());
        user.setRole(actor.role());
        user.setStatus(UserStatus.ACTIVE);
        return user;
    }

    private static CaseFile caseFile(UUID caseId, UUID leadOfficerId, UUID createdBy) {
        CaseFile caseFile = new CaseFile();
        caseFile.setId(caseId);
        caseFile.setCaseNumber("CASE-2026-001");
        caseFile.setTitle("Evidence review");
        caseFile.setDescription("Sensitive investigation");
        caseFile.setClassification(ClassificationLevel.CONFIDENTIAL);
        caseFile.setStatus(CaseStatus.UNDER_INVESTIGATION);
        caseFile.setLeadOfficerId(leadOfficerId);
        caseFile.setCreatedBy(createdBy);
        caseFile.setCreatedAt(Instant.parse("2026-01-01T10:00:00Z"));
        caseFile.setUpdatedAt(Instant.parse("2026-01-01T10:00:00Z"));
        return caseFile;
    }

    private void stubAuthenticated(AuthUser actor) {
        when(jwtService.parseToken(TOKEN)).thenReturn(
                new JwtClaims(actor.id(), actor.role(), Instant.now().plusSeconds(3600)));
        when(userRepository.findById(actor.id())).thenReturn(Optional.of(activeUser(actor)));
    }

    @Test
    void userWithoutCaseAccessGets403AndDenialIsAudited() throws Exception {
        AuthUser actor = actor();
        stubAuthenticated(actor);
        UUID caseId = UUID.randomUUID();
        CaseFile caseFile = caseFile(caseId, UUID.randomUUID(), UUID.randomUUID());
        when(caseRepository.findById(caseId)).thenReturn(Optional.of(caseFile));
        when(caseMemberRepository.findByCaseIdAndUserId(caseId, actor.id())).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/cases/{caseId}", caseId)
                        .header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"))
                .andExpect(jsonPath("$.message").value("You do not have permission to access this resource"))
                .andExpect(jsonPath("$.path").value("/api/cases/" + caseId));

        verify(auditService).logDeniedAccess(actor, caseId, null, "VIEW_CASE");
    }

    @Test
    void leadOfficerCanReadCaseAndNoDenialIsAudited() throws Exception {
        AuthUser actor = actor();
        stubAuthenticated(actor);
        UUID caseId = UUID.randomUUID();
        CaseFile caseFile = caseFile(caseId, actor.id(), actor.id());
        when(caseRepository.findById(caseId)).thenReturn(Optional.of(caseFile));
        when(caseMemberRepository.findByCaseIdAndUserId(caseId, actor.id())).thenReturn(Optional.empty());
        when(userRepository.findAllById(any())).thenReturn(List.of(activeUser(actor)));

        mockMvc.perform(get("/api/cases/{caseId}", caseId)
                        .header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(caseId.toString()))
                .andExpect(jsonPath("$.caseNumber").value("CASE-2026-001"))
                .andExpect(jsonPath("$.title").value("Evidence review"))
                .andExpect(jsonPath("$.myAccess").value("EDIT"));

        verify(auditService, never()).logDeniedAccess(any(), any(), any(), any());
    }

    @Test
    void requestWithoutTokenGets401JsonError() throws Exception {
        UUID caseId = UUID.randomUUID();

        mockMvc.perform(get("/api/cases/{caseId}", caseId))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.message").value("Authentication required"))
                .andExpect(jsonPath("$.path").value("/api/cases/" + caseId));

        verify(auditService, never()).logDeniedAccess(any(), any(), any(), any());
    }
}
