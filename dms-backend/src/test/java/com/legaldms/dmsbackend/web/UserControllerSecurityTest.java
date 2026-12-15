package com.legaldms.dmsbackend.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.legaldms.dmsbackend.config.CorsProperties;
import com.legaldms.dmsbackend.config.SecurityConfig;
import com.legaldms.dmsbackend.domain.User;
import com.legaldms.dmsbackend.domain.UserRole;
import com.legaldms.dmsbackend.domain.UserStatus;
import com.legaldms.dmsbackend.repository.UserRepository;
import com.legaldms.dmsbackend.security.AccessPolicy;
import com.legaldms.dmsbackend.security.JwtAuthenticationFilter;
import com.legaldms.dmsbackend.security.JwtClaims;
import com.legaldms.dmsbackend.security.JwtService;
import com.legaldms.dmsbackend.security.RestAccessDeniedHandler;
import com.legaldms.dmsbackend.security.RestAuthenticationEntryPoint;
import com.legaldms.dmsbackend.service.UserService;
import com.legaldms.dmsbackend.web.dto.PageResponse;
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

@WebMvcTest(controllers = UserController.class)
@Import({
        SecurityConfig.class,
        JwtAuthenticationFilter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        UserControllerSecurityTest.TestConfig.class
})
@TestPropertySource(properties = {"app.swagger.enabled=false"})
class UserControllerSecurityTest {

    private static final String TOKEN = "test.jwt.token";

    @TestConfiguration(proxyBeanMethods = false)
    static class TestConfig {
        @Bean
        CorsProperties corsProperties() {
            return new CorsProperties(List.of("http://localhost:5173"));
        }

        @Bean
        AccessPolicy accessPolicy() {
            return new AccessPolicy();
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private UserService userService;

    private void stubAuthenticated(UserRole role) {
        UUID userId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setEmail(role.name().toLowerCase() + "@example.test");
        user.setFullName(role.name());
        user.setRole(role);
        user.setStatus(UserStatus.ACTIVE);
        when(jwtService.parseToken(TOKEN)).thenReturn(new JwtClaims(userId, role, Instant.now().plusSeconds(3600)));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
    }

    @Test
    void nonAdminIsForbiddenByAccessPolicyMethodSecurity() throws Exception {
        stubAuthenticated(UserRole.INVESTIGATING_OFFICER);

        mockMvc.perform(get("/api/users").header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"))
                .andExpect(jsonPath("$.path").value("/api/users"));

        verify(userService, never()).list(any(), any(), any(), any(), any(), anyInt(), anyInt());
    }

    @Test
    void adminCanListUsers() throws Exception {
        stubAuthenticated(UserRole.ADMIN);
        when(userService.list(any(), any(), any(), any(), any(), anyInt(), anyInt()))
                .thenReturn(PageResponse.of(List.of(), 0, 20, 0));

        mockMvc.perform(get("/api/users").header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void unauthenticatedRequestGets401Json() throws Exception {
        mockMvc.perform(get("/api/users"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.path").value("/api/users"));
    }
}
