package com.legaldms.dmsbackend.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.legaldms.dmsbackend.domain.UserRole;
import com.legaldms.dmsbackend.domain.UserStatus;
import com.legaldms.dmsbackend.security.RateLimiter;
import com.legaldms.dmsbackend.service.AuthService;
import com.legaldms.dmsbackend.service.UserService;
import com.legaldms.dmsbackend.web.dto.AuthDtos;
import com.legaldms.dmsbackend.web.dto.UserDtos;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = AuthController.class)
@AutoConfigureMockMvc(addFilters = false)
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private com.legaldms.dmsbackend.security.JwtService jwtService;

    @MockitoBean
    private com.legaldms.dmsbackend.repository.UserRepository userRepository;

    @MockitoBean
    private RateLimiter rateLimiter;

    @org.junit.jupiter.api.BeforeEach
    void allowRateLimitByDefault() {
        when(rateLimiter.tryConsume(any(), any(Integer.class), any()))
                .thenReturn(new RateLimiter.RateLimitResult(true, 0));
    }

    @Test
    void loginAcceptsEmailAliasAndReturnsTokenAndUser() throws Exception {
        UUID userId = UUID.randomUUID();
        UserDtos.UserResponse user = new UserDtos.UserResponse(
                userId, "admin@example.test", "Administrator", null, UserRole.ADMIN, null, null,
                UserStatus.ACTIVE, false, false, null, null, null, Instant.parse("2026-01-01T00:00:00Z"),
                Instant.parse("2026-01-01T00:00:00Z"));
        AuthDtos.LoginResponse response = new AuthDtos.LoginResponse(
                "signed-jwt-token", "Bearer", Instant.parse("2026-01-01T01:00:00Z"), user);
        when(authService.login(new AuthDtos.LoginRequest("admin@example.test", "correct-password")))
                .thenReturn(response);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"admin@example.test","password":"correct-password"}
                                """))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.token").value("signed-jwt-token"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.user.id").value(userId.toString()))
                .andExpect(jsonPath("$.user.email").value("admin@example.test"))
                .andExpect(jsonPath("$.user.role").value("ADMIN"));

        verify(authService).login(new AuthDtos.LoginRequest("admin@example.test", "correct-password"));
    }

    @Test
    void loginAcceptsBadgeIdAndIdentifierFields() throws Exception {
        UUID userId = UUID.randomUUID();
        UserDtos.UserResponse user = new UserDtos.UserResponse(
                userId, "officer@example.test", "Officer", "BADGE-7", UserRole.INVESTIGATING_OFFICER, null, null,
                UserStatus.ACTIVE, false, false, null, null, null, null, null);
        AuthDtos.LoginResponse response = new AuthDtos.LoginResponse(
                "token-2", "Bearer", Instant.parse("2026-01-01T01:00:00Z"), user);
        when(authService.login(new AuthDtos.LoginRequest("BADGE-7", "correct-password"))).thenReturn(response);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"badgeId":"BADGE-7","password":"correct-password"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("token-2"))
                .andExpect(jsonPath("$.user.badgeId").value("BADGE-7"));

        verify(authService).login(new AuthDtos.LoginRequest("BADGE-7", "correct-password"));
    }

    @Test
    void loginReturnsConsistentJsonErrorWhenCredentialsAreInvalid() throws Exception {
        when(authService.login(any())).thenThrow(ApiException.unauthorized("Invalid credentials"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"identifier":"admin@example.test","password":"wrong-password"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.message").value("Invalid credentials"))
                .andExpect(jsonPath("$.path").value("/api/auth/login"));
    }

    @Test
    void loginValidationFailureReturnsBadRequestJsonWithoutCallingService() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"identifier":"admin@example.test","password":""}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("password")))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("password"))
                .andExpect(jsonPath("$.path").value("/api/auth/login"));

        verify(authService, never()).login(any());
    }

    @Test
    void loginLockedAccountReturnsLockedJsonError() throws Exception {
        when(authService.login(any())).thenThrow(ApiException.locked("Account is temporarily locked"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"identifier":"admin@example.test","password":"correct-password"}
                                """))
                .andExpect(status().isLocked())
                .andExpect(jsonPath("$.status").value(423))
                .andExpect(jsonPath("$.error").value("Locked"))
                .andExpect(jsonPath("$.message").value("Account is temporarily locked"))
                .andExpect(jsonPath("$.path").value("/api/auth/login"));
    }

    @Test
    void forgotPasswordAndResetPasswordReturn204() throws Exception {
        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"user@example.test"}
                                """))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"token":"raw-reset-token","newPassword":"StrongPassword123"}
                                """))
                .andExpect(status().isNoContent());
    }

    @Test
    void loginRateLimitReturns429WithRetryAfter() throws Exception {
        when(rateLimiter.tryConsume(any(), any(Integer.class), any()))
                .thenReturn(new RateLimiter.RateLimitResult(false, 42));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"identifier":"admin@example.test","password":"correct-password"}
                                """))
                .andExpect(status().isTooManyRequests())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header().string("Retry-After", "42"))
                .andExpect(jsonPath("$.status").value(429));

        verify(authService, never()).login(any());
    }
}
