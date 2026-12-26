package com.codethon.library.config;

import com.codethon.library.common.AuditService;
import com.codethon.library.domain.AccountStatus;
import com.codethon.library.domain.MemberType;
import com.codethon.library.domain.Role;
import com.codethon.library.entity.User;
import com.codethon.library.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Development-only, idempotent demo account bootstrapper for Librarian and Member roles.
 * The initial Admin account continues to be created strictly by {@link AdminBootstrapRunner}.
 *
 * Security guarantees:
 * - Active ONLY under Spring profile "dev" AND when app.demo.seed.enabled=true.
 * - Reads all credentials strictly from environment variables (no hardcoded passwords).
 * - Hashes passwords with the configured BCrypt PasswordEncoder.
 * - Never logs credentials or secrets.
 */
@Component
@Profile({"dev", "demo-test"})
@ConditionalOnProperty(name = "app.demo.seed.enabled", havingValue = "true")
public class DemoAccountBootstrapRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoAccountBootstrapRunner.class);

    private final DemoSeedProperties props;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public DemoAccountBootstrapRunner(
            DemoSeedProperties props,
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
        seedLibrarian(props.getLibrarian());
        seedMember(props.getMember());
    }

    private void seedLibrarian(DemoSeedProperties.AccountSpec spec) {
        String email = normalize(spec.getEmail());
        if (email.isBlank() || spec.getPassword() == null || spec.getPassword().length() < 8) {
            log.warn("Demo librarian seed skipped: email or password (min 8 chars) not provided via env vars.");
            return;
        }
        if (userRepository.existsByEmailIgnoreCase(email)) {
            log.info("Demo librarian seed skipped: account already exists.");
            return;
        }
        User lib = new User();
        lib.setFullName(spec.getName().isBlank() ? "Demo Librarian" : spec.getName().trim());
        lib.setEmail(email);
        lib.setCollegeId(spec.getStaffId().isBlank() ? null : spec.getStaffId().trim().toUpperCase());
        lib.setDepartment(spec.getDepartment().isBlank() ? "Library" : spec.getDepartment().trim());
        lib.setRole(Role.LIBRARIAN);
        lib.setAccountStatus(AccountStatus.ACTIVE);
        lib.setPasswordHash(passwordEncoder.encode(spec.getPassword()));
        lib.setMustChangePassword(false);
        lib.setActivatedAt(LocalDateTime.now());
        User saved = userRepository.save(lib);
        auditService.record(saved, "DEMO_LIBRARIAN_SEEDED", "USER", String.valueOf(saved.getId()),
                "Development demo librarian account seeded via env configuration.");
        log.info("Demo librarian account created (id={}).", saved.getId());
    }

    private void seedMember(DemoSeedProperties.MemberSpec spec) {
        String email = normalize(spec.getEmail());
        String collegeId = spec.getCollegeId() == null ? "" : spec.getCollegeId().trim().toUpperCase();
        if (email.isBlank() || collegeId.isBlank() || spec.getPassword() == null || spec.getPassword().length() < 8) {
            log.warn("Demo member seed skipped: email, college ID, or password (min 8 chars) not provided via env vars.");
            return;
        }
        if (userRepository.existsByEmailIgnoreCase(email) || userRepository.existsByCollegeIdIgnoreCase(collegeId)) {
            log.info("Demo member seed skipped: account already exists.");
            return;
        }
        User member = new User();
        member.setFullName(spec.getName().isBlank() ? "Demo Student" : spec.getName().trim());
        member.setEmail(email);
        member.setCollegeId(collegeId);
        member.setDepartment(spec.getDepartment().isBlank() ? "Computer Science" : spec.getDepartment().trim());
        member.setRole(Role.MEMBER);
        member.setMemberType(MemberType.STUDENT);
        member.setAccountStatus(AccountStatus.ACTIVE);
        member.setPasswordHash(passwordEncoder.encode(spec.getPassword()));
        member.setMustChangePassword(false);
        member.setActivatedAt(LocalDateTime.now());
        User saved = userRepository.save(member);
        auditService.record(saved, "DEMO_MEMBER_SEEDED", "USER", String.valueOf(saved.getId()),
                "Development demo student member account seeded via env configuration.");
        log.info("Demo member account created (id={}).", saved.getId());
    }

    private String normalize(String s) {
        return s == null ? "" : s.trim().toLowerCase();
    }
}
