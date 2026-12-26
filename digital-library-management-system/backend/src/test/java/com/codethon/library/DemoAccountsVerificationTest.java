package com.codethon.library;

import com.codethon.library.domain.Role;
import com.codethon.library.repository.UserRepository;
import com.codethon.library.security.JwtService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Verifies all 3 demo accounts strictly through real Spring Security, JWT, BCrypt,
 * AdminBootstrapRunner, DemoAccountBootstrapRunner, and MockMvc endpoints.
 * Credentials are read from environment variables only (never hardcoded).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"test", "demo-test"})
@TestPropertySource(properties = {
        "app.bootstrap.admin.enabled=true",
        "app.demo.seed.enabled=true"
})
@EnabledIfEnvironmentVariable(named = "LIBRA_ADMIN_PASSWORD", matches = ".+")
class DemoAccountsVerificationTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired JwtService jwtService;
    @Autowired UserRepository userRepository;
    @Autowired PasswordEncoder passwordEncoder;

    private String loginAndAssertRole(String email, String password, Role expectedRole) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("email", email, "password", password));
        String resp = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.role").value(expectedRole.name()))
                .andExpect(jsonPath("$.user.accountStatus").value("ACTIVE"))
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist())
                .andReturn().getResponse().getContentAsString();

        JsonNode node = objectMapper.readTree(resp);
        String token = node.path("token").asText();
        Claims claims = jwtService.parseClaims(token);
        assertThat(claims.get("role", String.class)).isEqualTo(expectedRole.name());

        var stored = userRepository.findByEmailIgnoreCase(email).orElseThrow();
        assertThat(stored.getPasswordHash()).isNotEqualTo(password);
        assertThat(passwordEncoder.matches(password, stored.getPasswordHash())).isTrue();
        return token;
    }

    @Test
    void allThreeDemoAccountsAuthenticateReceiveRoleJwtAndEnforceRbac() throws Exception {
        String adminEmail = System.getenv("LIBRA_ADMIN_EMAIL");
        String adminPwd = System.getenv("LIBRA_ADMIN_PASSWORD");
        String libEmail = System.getenv("LIBRA_DEMO_LIBRARIAN_EMAIL");
        String libPwd = System.getenv("LIBRA_DEMO_LIBRARIAN_PASSWORD");
        String memEmail = System.getenv("LIBRA_DEMO_MEMBER_EMAIL");
        String memPwd = System.getenv("LIBRA_DEMO_MEMBER_PASSWORD");

        // 1-3: ADMIN login, JWT, authorized Admin endpoint
        String adminToken = loginAndAssertRole(adminEmail, adminPwd, Role.ADMIN);
        mockMvc.perform(get("/api/v1/admin/dashboard").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        // 4-6: LIBRARIAN login, JWT, authorized Librarian endpoint
        String libToken = loginAndAssertRole(libEmail, libPwd, Role.LIBRARIAN);
        mockMvc.perform(get("/api/v1/librarian/dashboard").header("Authorization", "Bearer " + libToken))
                .andExpect(status().isOk());

        // 7-9: MEMBER login, JWT, authorized Member endpoint
        String memToken = loginAndAssertRole(memEmail, memPwd, Role.MEMBER);
        mockMvc.perform(get("/api/v1/members/dashboard").header("Authorization", "Bearer " + memToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/books").header("Authorization", "Bearer " + memToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(100));

        // 10: RBAC denials across unauthorized role endpoints
        mockMvc.perform(get("/api/v1/admin/dashboard").header("Authorization", "Bearer " + libToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/dashboard").header("Authorization", "Bearer " + memToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/librarian/dashboard").header("Authorization", "Bearer " + memToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/members/dashboard").header("Authorization", "Bearer " + libToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/members/dashboard").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());
    }
}
