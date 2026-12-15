package com.legaldms.dmsbackend.service;

import com.legaldms.dmsbackend.audit.AuditActions;
import com.legaldms.dmsbackend.audit.AuditService;
import com.legaldms.dmsbackend.audit.SecurityMetrics;
import com.legaldms.dmsbackend.config.PasswordResetProperties;
import com.legaldms.dmsbackend.domain.PasswordResetToken;
import com.legaldms.dmsbackend.domain.User;
import com.legaldms.dmsbackend.domain.UserStatus;
import com.legaldms.dmsbackend.repository.PasswordResetTokenRepository;
import com.legaldms.dmsbackend.repository.UserRepository;
import com.legaldms.dmsbackend.security.AuthUser;
import com.legaldms.dmsbackend.security.JwtService;
import com.legaldms.dmsbackend.storage.FileHashing;
import com.legaldms.dmsbackend.web.ApiException;
import com.legaldms.dmsbackend.web.dto.AuthDtos;
import com.legaldms.dmsbackend.web.dto.UserDtos;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final Duration LOCK_DURATION = Duration.ofMinutes(15);
    private static final Duration RESET_TOKEN_EXPIRY = Duration.ofMinutes(30);
    private static final String GENERIC_FORGOT_MESSAGE =
            "If an account with that email exists, a password reset link has been sent.";

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final UserService userService;
    private final AuditService auditService;
    private final EmailService emailService;
    private final NotificationService notificationService;
    private final SecurityMetrics securityMetrics;
    private final PasswordResetProperties passwordResetProperties;
    private final SecureRandom secureRandom = new SecureRandom();

    public AuthService(UserRepository userRepository, PasswordResetTokenRepository passwordResetTokenRepository,
                       PasswordEncoder passwordEncoder, JwtService jwtService, UserService userService,
                       AuditService auditService, EmailService emailService,
                       NotificationService notificationService, SecurityMetrics securityMetrics,
                       PasswordResetProperties passwordResetProperties) {
        this.userRepository = userRepository;
        this.passwordResetTokenRepository = passwordResetTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.userService = userService;
        this.auditService = auditService;
        this.emailService = emailService;
        this.notificationService = notificationService;
        this.securityMetrics = securityMetrics;
        this.passwordResetProperties = passwordResetProperties;
    }

    /**
     * noRollbackFor ensures failed-attempt counters and failure audit rows are
     * committed even though the method ends with an auth exception.
     */
    @Transactional(noRollbackFor = ApiException.class)
    public AuthDtos.LoginResponse login(AuthDtos.LoginRequest request) {
        String identifier = request.identifier().trim();
        User user = userRepository.findByEmailIgnoreCase(identifier)
                .or(() -> userRepository.findByBadgeId(identifier))
                .orElse(null);
        if (user == null) {
            auditLoginFailure(null, null, identifier, "INVALID_CREDENTIALS", null);
            throw ApiException.unauthorized("Invalid credentials");
        }
        if (user.getStatus() == UserStatus.DISABLED) {
            auditLoginFailure(user.getId(), user.getEmail(), null, "ACCOUNT_DISABLED", null);
            throw ApiException.forbidden("Account is disabled");
        }
        if (user.getStatus() == UserStatus.INVITED) {
            auditLoginFailure(user.getId(), user.getEmail(), null, "ACCOUNT_INVITED", null);
            throw ApiException.forbidden("Account is not activated");
        }

        Instant now = Instant.now();
        if (user.getFailedLoginCount() >= MAX_FAILED_ATTEMPTS) {
            Instant updatedAt = user.getUpdatedAt();
            if (updatedAt != null && updatedAt.isAfter(now.minus(LOCK_DURATION))) {
                auditLoginFailure(user.getId(), user.getEmail(), null, "ACCOUNT_LOCKED", user.getFailedLoginCount());
                throw ApiException.locked("Account is temporarily locked due to too many failed login attempts");
            }
            user.setFailedLoginCount(0);
        }

        String passwordHash = user.getPasswordHash();
        if (passwordHash == null || !passwordEncoder.matches(request.password(), passwordHash)) {
            int attempts = user.getFailedLoginCount() + 1;
            user.setFailedLoginCount(attempts);
            userRepository.saveAndFlush(user);
            auditLoginFailure(user.getId(), user.getEmail(), null,
                    attempts >= MAX_FAILED_ATTEMPTS ? "INVALID_CREDENTIALS_LOCKED" : "INVALID_CREDENTIALS", attempts);
            throw ApiException.unauthorized("Invalid credentials");
        }

        user.setFailedLoginCount(0);
        user.setLastLoginAt(now);
        user = userRepository.saveAndFlush(user);
        String token = jwtService.generateToken(user.getId(), user.getRole());
        securityMetrics.recordLoginSuccess();
        auditService.log(AuthUser.from(user), AuditActions.LOGIN_SUCCESS, "user", user.getId(), null,
                Map.of("method", "password"));
        return new AuthDtos.LoginResponse(token, "Bearer", now.plus(jwtService.getExpiry()),
                userService.toResponse(user));
    }

    @Transactional(readOnly = true)
    public UserDtos.UserResponse me(AuthUser actor) {
        return userService.me(actor);
    }

    @Transactional
    public AuthDtos.MessageResponse forgotPassword(AuthDtos.ForgotPasswordRequest request) {
        String email = request.email().trim().toLowerCase();
        User user = userRepository.findByEmailIgnoreCase(email).orElse(null);
        if (user != null && user.getStatus() == UserStatus.ACTIVE) {
            Instant now = Instant.now();
            passwordResetTokenRepository.invalidateActiveForUser(user.getId(), now);
            byte[] randomBytes = new byte[32];
            secureRandom.nextBytes(randomBytes);
            String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
            PasswordResetToken token = new PasswordResetToken();
            token.setUserId(user.getId());
            token.setTokenHash(FileHashing.sha256Hex(rawToken));
            token.setExpiresAt(now.plus(RESET_TOKEN_EXPIRY));
            token.setCreatedAt(now);
            passwordResetTokenRepository.saveAndFlush(token);
            auditService.log(AuthUser.from(user), AuditActions.PASSWORD_RESET_REQUESTED, "user", user.getId(), null,
                    Map.of());
            notificationService.create(user.getId(), "PASSWORD_RESET_REQUESTED",
                    "A password reset was requested for your account", null);
            emailService.sendPasswordResetEmail(user.getEmail(), user.getFullName(), rawToken);
        }
        return new AuthDtos.MessageResponse(GENERIC_FORGOT_MESSAGE);
    }

    @Transactional
    public AuthDtos.MessageResponse resetPassword(AuthDtos.ResetPasswordRequest request) {
        String tokenHash = FileHashing.sha256Hex(request.token().trim());
        PasswordResetToken resetToken = passwordResetTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> ApiException.badRequest("Invalid or expired reset token"));
        Instant now = Instant.now();
        if (resetToken.getUsedAt() != null || !resetToken.getExpiresAt().isAfter(now)) {
            throw ApiException.badRequest("Invalid or expired reset token");
        }
        User user = userRepository.findById(resetToken.getUserId())
                .orElseThrow(() -> ApiException.badRequest("Invalid or expired reset token"));
        if (user.getStatus() == UserStatus.DISABLED) {
            throw ApiException.forbidden("Account is disabled");
        }
        if (user.getStatus() == UserStatus.INVITED) {
            user.setStatus(UserStatus.ACTIVE);
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.setFailedLoginCount(0);
        user = userRepository.saveAndFlush(user);
        resetToken.setUsedAt(now);
        passwordResetTokenRepository.save(resetToken);
        passwordResetTokenRepository.invalidateActiveForUser(user.getId(), now);
        auditService.log(AuthUser.from(user), AuditActions.PASSWORD_RESET_COMPLETED, "user", user.getId(), null,
                Map.of());
        return new AuthDtos.MessageResponse("Password has been reset successfully");
    }

    private void auditLoginFailure(UUID userId, String userEmail, String identifier, String reason,
                                   Integer failedAttempts) {
        securityMetrics.recordLoginFailure();
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("reason", reason);
        if (identifier != null) {
            details.put("identifier", identifier);
        }
        if (failedAttempts != null) {
            details.put("failedAttempts", failedAttempts);
        }
        auditService.log(userId, userEmail, AuditActions.LOGIN_FAILED, "auth", userId, null, details);
    }
}
