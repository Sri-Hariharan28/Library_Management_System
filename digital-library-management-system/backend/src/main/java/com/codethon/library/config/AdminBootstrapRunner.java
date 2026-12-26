package com.codethon.library.config;

import com.codethon.library.common.AuditService;
import com.codethon.library.domain.AccountStatus;
import com.codethon.library.domain.Role;
import com.codethon.library.entity.User;
import com.codethon.library.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Secure, idempotent initial Administrator bootstrapper.
 * Reads credentials strictly from environment variables (app.bootstrap.admin.*).
 * Never logs or persists plaintext passwords.
 */
@Component
public class AdminBootstrapRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapRunner.class);

    private final AdminBootstrapProperties props;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public AdminBootstrapRunner(
            AdminBootstrapProperties props,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            AuditService auditService
    ) {
        this.props = props;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!props.isEnabled()) {
            return;
        }
        if (userRepository.existsByRole(Role.ADMIN)) {
            log.info("Admin bootstrap skipped: an administrator account already exists.");
            return;
        }
        String email = props.getEmail() == null ? "" : props.getEmail().trim().toLowerCase();
        String name = props.getName() == null ? "" : props.getName().trim();
        String password = props.getPassword() == null ? "" : props.getPassword();

        if (email.isBlank() || name.isBlank() || password.length() < 8) {
            throw new IllegalStateException(
                    "Admin bootstrap is enabled, but LIBRA_ADMIN_EMAIL, LIBRA_ADMIN_NAME, or LIBRA_ADMIN_PASSWORD (min 8 chars) is missing."
            );
        }
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new IllegalStateException("Admin bootstrap failed: configured email is already registered to another account.");
        }

        User admin = new User();
        admin.setFullName(name);
        admin.setEmail(email);
        admin.setPasswordHash(passwordEncoder.encode(password));
        admin.setRole(Role.ADMIN);
        admin.setAccountStatus(AccountStatus.ACTIVE);
        admin.setMustChangePassword(true);
        admin.setActivatedAt(LocalDateTime.now());
        User saved = userRepository.save(admin);

        auditService.record(saved, "ADMIN_BOOTSTRAP_CREATED", "USER", String.valueOf(saved.getId()),
                "Initial administrator account created via environment bootstrap.");
        log.info("Initial administrator account created successfully (id={}).", saved.getId());
    }
}
