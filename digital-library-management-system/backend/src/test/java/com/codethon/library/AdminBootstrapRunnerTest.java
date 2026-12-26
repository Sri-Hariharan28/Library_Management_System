package com.codethon.library;

import com.codethon.library.config.AdminBootstrapProperties;
import com.codethon.library.config.AdminBootstrapRunner;
import com.codethon.library.domain.Role;
import com.codethon.library.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AdminBootstrapRunnerTest {

    @Autowired AdminBootstrapRunner runner;
    @Autowired AdminBootstrapProperties props;
    @Autowired UserRepository userRepository;
    @Autowired PasswordEncoder passwordEncoder;

    @Test
    void bootstrapCreatesAdminIdempotentlyAndHashesPassword() {
        props.setEnabled(true);
        props.setEmail("bootstrap.admin@college.edu");
        props.setName("Bootstrap Admin");
        props.setPassword("StrongAdminPass!23");

        runner.run(new DefaultApplicationArguments());
        var admin = userRepository.findByEmailIgnoreCase("bootstrap.admin@college.edu").orElseThrow();
        assertThat(admin.getRole()).isEqualTo(Role.ADMIN);
        assertThat(admin.isMustChangePassword()).isTrue();
        assertThat(admin.getPasswordHash()).isNotEqualTo("StrongAdminPass!23");
        assertThat(passwordEncoder.matches("StrongAdminPass!23", admin.getPasswordHash())).isTrue();

        // Second run must be idempotent and not duplicate
        long countBefore = userRepository.countByRole(Role.ADMIN);
        runner.run(new DefaultApplicationArguments());
        assertThat(userRepository.countByRole(Role.ADMIN)).isEqualTo(countBefore);
        props.setEnabled(false);
    }

    @Test
    void bootstrapFailsFastWhenEnabledWithMissingPassword() {
        props.setEnabled(true);
        props.setEmail("bad@college.edu");
        props.setName("Admin");
        props.setPassword("");

        assertThatThrownBy(() -> runner.run(new DefaultApplicationArguments()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("LIBRA_ADMIN_PASSWORD");
        props.setEnabled(false);
    }
}
