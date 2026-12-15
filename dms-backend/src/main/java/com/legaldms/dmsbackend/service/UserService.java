package com.legaldms.dmsbackend.service;

import com.legaldms.dmsbackend.audit.AuditActions;
import com.legaldms.dmsbackend.audit.AuditService;
import com.legaldms.dmsbackend.domain.Department;
import com.legaldms.dmsbackend.domain.PasswordResetToken;
import com.legaldms.dmsbackend.domain.User;
import com.legaldms.dmsbackend.domain.UserRole;
import com.legaldms.dmsbackend.domain.UserStatus;
import com.legaldms.dmsbackend.repository.DepartmentRepository;
import com.legaldms.dmsbackend.repository.PasswordResetTokenRepository;
import com.legaldms.dmsbackend.repository.UserRepository;
import com.legaldms.dmsbackend.security.AuthUser;
import com.legaldms.dmsbackend.security.SignatureVerifier;
import com.legaldms.dmsbackend.storage.FileHashing;
import com.legaldms.dmsbackend.web.ApiException;
import com.legaldms.dmsbackend.web.dto.PageResponse;
import com.legaldms.dmsbackend.web.dto.UserDtos;
import jakarta.persistence.criteria.Predicate;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private static final Duration INVITE_TOKEN_EXPIRY = Duration.ofHours(24);

    private final UserRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final SignatureVerifier signatureVerifier;
    private final AuditService auditService;
    private final EmailService emailService;
    private final SecureRandom secureRandom = new SecureRandom();

    public UserService(UserRepository userRepository, DepartmentRepository departmentRepository,
                       PasswordResetTokenRepository passwordResetTokenRepository,
                       PasswordEncoder passwordEncoder, SignatureVerifier signatureVerifier,
                       AuditService auditService, EmailService emailService) {
        this.userRepository = userRepository;
        this.departmentRepository = departmentRepository;
        this.passwordResetTokenRepository = passwordResetTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.signatureVerifier = signatureVerifier;
        this.auditService = auditService;
        this.emailService = emailService;
    }

    @Transactional(readOnly = true)
    public PageResponse<UserDtos.UserResponse> list(AuthUser actor, String search, UserRole role, UserStatus status,
                                                    UUID departmentId, int page, int size) {
        if (actor == null) {
            throw new AccessDeniedException("Access denied");
        }
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        Specification<User> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("email")), pattern),
                        cb.like(cb.lower(root.get("fullName")), pattern),
                        cb.like(cb.lower(cb.coalesce(root.get("badgeId"), "")), pattern)));
            }
            if (role != null) {
                predicates.add(cb.equal(root.get("role"), role));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (departmentId != null) {
                predicates.add(cb.equal(root.get("departmentId"), departmentId));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        Page<User> users = userRepository.findAll(spec,
                PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt")));
        Map<UUID, String> departments = departmentNames();
        return PageResponse.from(users, user -> toResponse(user, departments));
    }

    @Transactional
    public UserDtos.UserResponse invite(AuthUser actor, UserDtos.InviteUserRequest request) {
        requireAdmin(actor);
        String email = request.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("A user with this email already exists");
        }
        String badgeId = trimToNull(request.badgeId());
        if (badgeId != null && userRepository.existsByBadgeId(badgeId)) {
            throw ApiException.conflict("A user with this badge ID already exists");
        }
        Department department = null;
        if (request.departmentId() != null) {
            department = departmentRepository.findById(request.departmentId())
                    .orElseThrow(() -> ApiException.badRequest("Department not found"));
        }
        User user = new User();
        user.setEmail(email);
        user.setFullName(request.fullName().trim());
        user.setBadgeId(badgeId);
        user.setRole(request.role());
        user.setDepartmentId(department == null ? null : department.getId());
        user.setStatus(UserStatus.INVITED);
        user.setTwoFactorEnabled(false);
        user.setFailedLoginCount(0);
        user = userRepository.saveAndFlush(user);
        Instant now = Instant.now();
        byte[] randomBytes = new byte[32];
        secureRandom.nextBytes(randomBytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
        PasswordResetToken inviteToken = new PasswordResetToken();
        inviteToken.setUserId(user.getId());
        inviteToken.setTokenHash(FileHashing.sha256Hex(rawToken));
        inviteToken.setExpiresAt(now.plus(INVITE_TOKEN_EXPIRY));
        inviteToken.setCreatedAt(now);
        passwordResetTokenRepository.saveAndFlush(inviteToken);
        emailService.sendInviteEmail(user.getEmail(), user.getFullName(), rawToken);

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("email", user.getEmail());
        details.put("role", user.getRole().name());
        auditService.log(actor, AuditActions.USER_INVITED, "user", user.getId(), null, details);
        return toResponse(user, departmentNames());
    }

    @Transactional(readOnly = true)
    public List<UserDtos.UserLookupResponse> lookup(String q, UserRole role) {
        Specification<User> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("status"), UserStatus.ACTIVE));
            if (q != null && !q.isBlank()) {
                String pattern = "%" + q.trim().toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("fullName")), pattern),
                        cb.like(cb.lower(root.get("email")), pattern)));
            }
            if (role != null) {
                predicates.add(cb.equal(root.get("role"), role));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        return userRepository.findAll(spec, PageRequest.of(0, 50, Sort.by(Sort.Direction.ASC, "fullName")))
                .getContent().stream()
                .map(u -> new UserDtos.UserLookupResponse(u.getId(), u.getFullName(), u.getRole()))
                .toList();
    }

    @Transactional
    public UserDtos.UserResponse update(AuthUser actor, UUID userId, UserDtos.UpdateUserRequest request) {
        requireAdmin(actor);
        User user = userRepository.findById(userId).orElseThrow(() -> ApiException.notFound("User not found"));
        Map<String, Object> changed = new LinkedHashMap<>();
        if (request.fullName() != null) {
            if (request.fullName().isBlank()) {
                throw ApiException.badRequest("Full name cannot be blank");
            }
            user.setFullName(request.fullName().trim());
            changed.put("fullName", user.getFullName());
        }
        if (request.role() != null) {
            user.setRole(request.role());
            changed.put("role", request.role().name());
        }
        if (request.status() != null) {
            user.setStatus(request.status());
            changed.put("status", request.status().name());
        }
        if (request.departmentId() != null) {
            if (!departmentRepository.existsById(request.departmentId())) {
                throw ApiException.badRequest("Department not found");
            }
            user.setDepartmentId(request.departmentId());
            changed.put("departmentId", request.departmentId());
        }
        if (request.badgeId() != null) {
            String badgeId = trimToNull(request.badgeId());
            if (badgeId != null) {
                userRepository.findByBadgeId(badgeId).ifPresent(existing -> {
                    if (!existing.getId().equals(userId)) {
                        throw ApiException.conflict("A user with this badge ID already exists");
                    }
                });
            }
            user.setBadgeId(badgeId);
            changed.put("badgeId", badgeId);
        }
        if (changed.isEmpty()) {
            throw ApiException.badRequest("No fields to update");
        }
        user = userRepository.saveAndFlush(user);
        auditService.log(actor, AuditActions.USER_UPDATED, "user", user.getId(), null, changed);
        return toResponse(user, departmentNames());
    }

    @Transactional(readOnly = true)
    public UserDtos.UserResponse me(AuthUser actor) {
        User user = userRepository.findById(actor.id()).orElseThrow(() -> ApiException.notFound("User not found"));
        return toResponse(user);
    }

    @Transactional
    public UserDtos.UserResponse updateProfile(AuthUser actor, UserDtos.UpdateProfileRequest request) {
        User user = userRepository.findById(actor.id()).orElseThrow(() -> ApiException.notFound("User not found"));
        Map<String, Object> changed = new LinkedHashMap<>();
        if (request.fullName() != null) {
            if (request.fullName().isBlank()) {
                throw ApiException.badRequest("Full name cannot be blank");
            }
            user.setFullName(request.fullName().trim());
            changed.put("fullName", user.getFullName());
        }
        if (request.badgeId() != null) {
            String badgeId = trimToNull(request.badgeId());
            if (badgeId != null) {
                User currentUser = user;
                userRepository.findByBadgeId(badgeId).ifPresent(existing -> {
                    if (!existing.getId().equals(currentUser.getId())) {
                        throw ApiException.conflict("A user with this badge ID already exists");
                    }
                });
            }
            user.setBadgeId(badgeId);
            changed.put("badgeId", badgeId);
        }
        if (request.departmentId() != null) {
            if (!departmentRepository.existsById(request.departmentId())) {
                throw ApiException.badRequest("Department not found");
            }
            user.setDepartmentId(request.departmentId());
            changed.put("departmentId", request.departmentId());
        }
        boolean passwordChanged = false;
        if (request.newPassword() != null && !request.newPassword().isBlank()) {
            if (request.currentPassword() == null || request.currentPassword().isBlank()) {
                throw ApiException.badRequest("Current password is required to set a new password");
            }
            if (user.getPasswordHash() == null
                    || !passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
                throw ApiException.badRequest("Current password is incorrect");
            }
            user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
            passwordChanged = true;
        }
        if (changed.isEmpty() && !passwordChanged) {
            throw ApiException.badRequest("No fields to update");
        }
        user = userRepository.saveAndFlush(user);
        if (!changed.isEmpty()) {
            auditService.log(actor, AuditActions.PROFILE_UPDATED, "user", user.getId(), null, changed);
        }
        if (passwordChanged) {
            auditService.log(actor, AuditActions.PASSWORD_CHANGED, "user", user.getId(), null, Map.of());
        }
        return toResponse(user);
    }

    @Transactional
    public void changePassword(AuthUser actor, UserDtos.ChangePasswordRequest request) {
        User user = userRepository.findById(actor.id()).orElseThrow(() -> ApiException.notFound("User not found"));
        if (user.getPasswordHash() == null
                || !passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw ApiException.badRequest("Current password is incorrect");
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.saveAndFlush(user);
        auditService.log(actor, AuditActions.PASSWORD_CHANGED, "user", user.getId(), null, Map.of());
    }

    @Transactional
    public UserDtos.UserResponse updateSigningKey(AuthUser actor, UserDtos.SigningKeyRequest request) {
        User user = userRepository.findById(actor.id()).orElseThrow(() -> ApiException.notFound("User not found"));
        String publicKey = request.publicKey().trim();
        if (!signatureVerifier.isValidPublicKey(publicKey)) {
            throw ApiException.badRequest("Invalid public key: expected a base64 or PEM encoded X.509 RSA or EC public key");
        }
        String fingerprint = trimToNull(request.keyFingerprint());
        if (fingerprint == null) {
            fingerprint = computeFingerprint(publicKey);
        }
        user.setSigningPublicKey(publicKey);
        user.setKeyFingerprint(fingerprint);
        user = userRepository.saveAndFlush(user);
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("keyFingerprint", fingerprint);
        auditService.log(actor, AuditActions.SIGNING_KEY_UPDATED, "user", user.getId(), null, details);
        return toResponse(user);
    }

    @Transactional(readOnly = true)
    public UserDtos.UserResponse toResponse(User user) {
        String departmentName = null;
        if (user.getDepartmentId() != null) {
            departmentName = departmentRepository.findById(user.getDepartmentId()).map(Department::getName).orElse(null);
        }
        return map(user, departmentName);
    }

    private Map<UUID, String> departmentNames() {
        return departmentRepository.findAll().stream()
                .collect(Collectors.toMap(Department::getId, Department::getName));
    }

    private UserDtos.UserResponse toResponse(User user, Map<UUID, String> departments) {
        String departmentName = user.getDepartmentId() == null ? null : departments.get(user.getDepartmentId());
        return map(user, departmentName);
    }

    private UserDtos.UserResponse map(User user, String departmentName) {
        return new UserDtos.UserResponse(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getBadgeId(),
                user.getRole(),
                user.getDepartmentId(),
                departmentName,
                user.getStatus(),
                user.isTwoFactorEnabled(),
                user.getSigningPublicKey() != null && !user.getSigningPublicKey().isBlank(),
                user.getSigningPublicKey(),
                user.getKeyFingerprint(),
                user.getLastLoginAt(),
                user.getCreatedAt(),
                user.getUpdatedAt());
    }

    private void requireAdmin(AuthUser actor) {
        if (actor == null || actor.role() != UserRole.ADMIN) {
            throw new AccessDeniedException("Administrator access is required");
        }
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String computeFingerprint(String publicKeyText) {
        String stripped = publicKeyText
                .replaceAll("-----BEGIN [A-Z0-9 ]+-----", "")
                .replaceAll("-----END [A-Z0-9 ]+-----", "")
                .replaceAll("\\s+", "");
        byte[] der = Base64.getDecoder().decode(stripped);
        return FileHashing.sha256Hex(der);
    }
}
