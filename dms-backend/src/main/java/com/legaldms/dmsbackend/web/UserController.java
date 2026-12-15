package com.legaldms.dmsbackend.web;

import com.legaldms.dmsbackend.domain.UserRole;
import com.legaldms.dmsbackend.domain.UserStatus;
import com.legaldms.dmsbackend.security.AuthUser;
import com.legaldms.dmsbackend.service.UserService;
import com.legaldms.dmsbackend.web.dto.PageResponse;
import com.legaldms.dmsbackend.web.dto.UserDtos;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    @PreAuthorize("@accessPolicy.canManageUsers(principal)")
    public PageResponse<UserDtos.UserResponse> list(
            @AuthenticationPrincipal AuthUser actor,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) UserRole role,
            @RequestParam(required = false) UserStatus status,
            @RequestParam(required = false) UUID departmentId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        String query = q != null ? q : search;
        return userService.list(actor, query, role, status, departmentId, page, size);
    }

    @GetMapping("/lookup")
    @PreAuthorize("isAuthenticated()")
    public List<UserDtos.UserLookupResponse> lookup(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) UserRole role) {
        return userService.lookup(q, role);
    }

    @PostMapping({"/invite", ""})
    @PreAuthorize("@accessPolicy.canManageUsers(principal)")
    @ResponseStatus(HttpStatus.CREATED)
    public UserDtos.UserResponse invite(@AuthenticationPrincipal AuthUser actor,
                                        @Valid @RequestBody UserDtos.InviteUserRequest request) {
        return userService.invite(actor, request);
    }

    @RequestMapping(value = "/{userId}", method = {RequestMethod.PATCH, RequestMethod.PUT})
    @PreAuthorize("@accessPolicy.canManageUsers(principal)")
    public UserDtos.UserResponse update(@AuthenticationPrincipal AuthUser actor, @PathVariable UUID userId,
                                        @Valid @RequestBody UserDtos.UpdateUserRequest request) {
        return userService.update(actor, userId, request);
    }

    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    public UserDtos.UserResponse me(@AuthenticationPrincipal AuthUser actor) {
        return userService.me(actor);
    }

    @PutMapping("/me")
    @PreAuthorize("isAuthenticated()")
    public UserDtos.UserResponse updateProfile(@AuthenticationPrincipal AuthUser actor,
                                               @Valid @RequestBody UserDtos.UpdateProfileRequest request) {
        return userService.updateProfile(actor, request);
    }

    @PutMapping("/me/password")
    @PreAuthorize("isAuthenticated()")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@AuthenticationPrincipal AuthUser actor,
                               @Valid @RequestBody UserDtos.ChangePasswordRequest request) {
        userService.changePassword(actor, request);
    }

    @PutMapping("/me/signing-key")
    @PreAuthorize("isAuthenticated()")
    public UserDtos.UserResponse updateSigningKey(@AuthenticationPrincipal AuthUser actor,
                                                  @Valid @RequestBody UserDtos.SigningKeyRequest request) {
        return userService.updateSigningKey(actor, request);
    }
}
