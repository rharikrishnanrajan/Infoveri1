package com.legaldms.dmsbackend.config;

import com.legaldms.dmsbackend.audit.AuditActions;
import com.legaldms.dmsbackend.audit.AuditService;
import com.legaldms.dmsbackend.domain.User;
import com.legaldms.dmsbackend.domain.UserRole;
import com.legaldms.dmsbackend.domain.UserStatus;
import com.legaldms.dmsbackend.repository.UserRepository;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates the first ACTIVE ADMIN user on startup only when the users table is
 * completely empty and both bootstrap environment variables are provided.
 */
@Component
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final BootstrapProperties bootstrapProperties;
    private final AuditService auditService;

    public AdminBootstrap(UserRepository userRepository, PasswordEncoder passwordEncoder,
                          BootstrapProperties bootstrapProperties, AuditService auditService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.bootstrapProperties = bootstrapProperties;
        this.auditService = auditService;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepository.count() > 0) {
            return;
        }
        String email = bootstrapProperties.adminEmail();
        String password = bootstrapProperties.adminPassword();
        if (email == null || email.isBlank() || password == null || password.isBlank()) {
            log.info("Admin bootstrap skipped: no users exist and ADMIN_EMAIL/ADMIN_PASSWORD are not both set");
            return;
        }
        User admin = new User();
        admin.setEmail(email.trim().toLowerCase());
        admin.setPasswordHash(passwordEncoder.encode(password));
        admin.setFullName("Administrator");
        admin.setRole(UserRole.ADMIN);
        admin.setStatus(UserStatus.ACTIVE);
        admin.setTwoFactorEnabled(false);
        admin.setFailedLoginCount(0);
        admin = userRepository.saveAndFlush(admin);
        auditService.log(admin.getId(), admin.getEmail(), AuditActions.ADMIN_BOOTSTRAP, "user", admin.getId(), null,
                Map.of("role", UserRole.ADMIN.name()));
        log.info("Bootstrap admin user created");
    }
}
