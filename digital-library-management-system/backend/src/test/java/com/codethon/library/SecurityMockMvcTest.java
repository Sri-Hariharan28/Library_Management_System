package com.codethon.library;

import com.codethon.library.auth.AuthService;
import com.codethon.library.auth.dto.AuthDtos.*;
import com.codethon.library.account.AccountService;
import com.codethon.library.domain.AccountStatus;
import com.codethon.library.domain.MemberType;
import com.codethon.library.domain.Role;
import com.codethon.library.entity.User;
import com.codethon.library.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class SecurityMockMvcTest {

    @Autowired MockMvc mockMvc;
    @Autowired AuthService authService;
    @Autowired AccountService accountService;
    @Autowired UserRepository userRepository;

    @Test
    void healthAndOpenApiArePublicWhilePrivateApisRequireAuth() throws Exception {
        mockMvc.perform(get("/api/v1/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/books"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/admin/dashboard"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void memberCannotAccessAdminOrLibrarianEndpointsAndWebhookRejectsBadSignature() throws Exception {
        User lib = new User();
        lib.setFullName("Sec Lib");
        lib.setEmail("sec.lib@college.edu");
        lib.setPasswordHash("x");
        lib.setRole(Role.LIBRARIAN);
        lib.setAccountStatus(AccountStatus.ACTIVE);
        lib = userRepository.save(lib);

        UserDto m = authService.registerMember(new RegisterMemberRequest(
                "ST-SEC-1", "Sec Member", "sec.m@college.edu", "CSE", MemberType.STUDENT, "Pass12345", "Pass12345"
        ));
        accountService.activateMember(m.id(), lib.getId());
        AuthResponse login = authService.login(new LoginRequest("sec.m@college.edu", "Pass12345"));

        mockMvc.perform(get("/api/v1/books").header("Authorization", "Bearer " + login.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.totalElements").value(100));

        mockMvc.perform(get("/api/v1/admin/dashboard").header("Authorization", "Bearer " + login.token()))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/librarian/dashboard").header("Authorization", "Bearer " + login.token()))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/payments/webhook")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("x-webhook-timestamp", "123456")
                        .header("x-webhook-signature", "invalid-signature")
                        .content("{\"type\":\"PAYMENT_SUCCESS_WEBHOOK\"}"))
                .andExpect(status().isUnauthorized());
    }
}
