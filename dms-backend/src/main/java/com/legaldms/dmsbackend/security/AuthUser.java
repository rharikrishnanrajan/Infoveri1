package com.legaldms.dmsbackend.security;

import com.legaldms.dmsbackend.domain.User;
import com.legaldms.dmsbackend.domain.UserRole;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

/**
 * Authenticated principal stored in the SecurityContext for the duration of a
 * request. It is intentionally small and contains no credentials.
 */
public record AuthUser(UUID id, String email, String fullName, UserRole role) {

    public static AuthUser from(User user) {
        return new AuthUser(user.getId(), user.getEmail(), user.getFullName(), user.getRole());
    }

    public List<GrantedAuthority> authorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }
}
