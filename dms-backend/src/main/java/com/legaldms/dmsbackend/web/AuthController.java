package com.legaldms.dmsbackend.web;

import com.legaldms.dmsbackend.security.AuthUser;
import com.legaldms.dmsbackend.security.RateLimiter;
import com.legaldms.dmsbackend.service.AuthService;
import com.legaldms.dmsbackend.service.UserService;
import com.legaldms.dmsbackend.web.dto.AuthDtos;
import com.legaldms.dmsbackend.web.dto.UserDtos;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.time.Duration;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final int LOGIN_MAX_REQUESTS = 10;
    private static final Duration LOGIN_WINDOW = Duration.ofMinutes(1);
    private static final int RESET_MAX_REQUESTS = 5;
    private static final Duration RESET_WINDOW = Duration.ofMinutes(15);

    private final AuthService authService;
    private final UserService userService;
    private final RateLimiter rateLimiter;

    public AuthController(AuthService authService, UserService userService,
                          ObjectProvider<RateLimiter> rateLimiterProvider) {
        this.authService = authService;
        this.userService = userService;
        this.rateLimiter = rateLimiterProvider.getIfAvailable();
    }

    @PostMapping("/login")
    public AuthDtos.LoginResponse login(@Valid @RequestBody AuthDtos.LoginRequest request,
                                        HttpServletRequest httpRequest) {
        String ip = clientIp(httpRequest);
        checkLimit("login:ip:" + ip, LOGIN_MAX_REQUESTS, LOGIN_WINDOW);
        checkLimit("login:id:" + request.identifier().trim().toLowerCase(), LOGIN_MAX_REQUESTS, LOGIN_WINDOW);
        return authService.login(request);
    }

    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    public UserDtos.UserResponse me(@AuthenticationPrincipal AuthUser actor) {
        return userService.me(actor);
    }

    @PostMapping("/forgot-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void forgotPassword(@Valid @RequestBody AuthDtos.ForgotPasswordRequest request,
                               HttpServletRequest httpRequest) {
        String ip = clientIp(httpRequest);
        checkLimit("forgot:ip:" + ip, RESET_MAX_REQUESTS, RESET_WINDOW);
        checkLimit("forgot:email:" + request.email().trim().toLowerCase(), RESET_MAX_REQUESTS, RESET_WINDOW);
        authService.forgotPassword(request);
    }

    @PostMapping("/reset-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetPassword(@Valid @RequestBody AuthDtos.ResetPasswordRequest request,
                              HttpServletRequest httpRequest) {
        String ip = clientIp(httpRequest);
        checkLimit("reset:ip:" + ip, RESET_MAX_REQUESTS, RESET_WINDOW);
        authService.resetPassword(request);
    }

    private void checkLimit(String key, int maxRequests, Duration window) {
        if (rateLimiter == null) {
            return;
        }
        RateLimiter.RateLimitResult result = rateLimiter.tryConsume(key, maxRequests, window);
        if (!result.allowed()) {
            throw new RateLimitExceededException("Too many requests. Please try again later.",
                    result.retryAfterSeconds());
        }
    }

    private static String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            int comma = forwarded.indexOf(',');
            return (comma > 0 ? forwarded.substring(0, comma) : forwarded).trim();
        }
        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) {
            return realIp.trim();
        }
        return request.getRemoteAddr();
    }
}
