package com.chamodya.incident_management.integration;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
class UserAdminApiTest extends AbstractIntegrationTest {

    private static final String PASSWORD = "Password123";

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbc;

    private record Account(long id, String email, String token) {}

    @Test
    void adminListsUsersAndNeverSeesPasswords() throws Exception {
        Account admin = createAccount("admin", "ADMIN");

        mockMvc.perform(get("/api/admin/users").param("page", "0").param("size", "5")
                        .header("Authorization", bearer(admin.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.content[0].active").exists())
                .andExpect(jsonPath("$.content[0].passwordHash").doesNotExist())
                .andExpect(jsonPath("$.content[0].password").doesNotExist());
    }

    @Test
    void anEmployeeCannotListUsers() throws Exception {
        Account employee = createAccount("emp", "EMPLOYEE");

        mockMvc.perform(get("/api/admin/users")
                        .header("Authorization", bearer(employee.token())))
                .andExpect(status().isForbidden());
    }

    @Test
    void aRoleChangeTakesEffectAtOnceWithTheOldToken() throws Exception {
        Account admin = createAccount("boss", "ADMIN");
        Account user = createAccount("user", "EMPLOYEE");

        mockMvc.perform(get("/api/admin/ping").header("Authorization", bearer(user.token())))
                .andExpect(status().isForbidden());

        changeRole(admin, user.id(), "ADMIN").andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN"));

        // the user's token was issued while he was an EMPLOYEE, but the database role wins
        mockMvc.perform(get("/api/admin/ping").header("Authorization", bearer(user.token())))
                .andExpect(status().isOk());

        changeRole(admin, user.id(), "EMPLOYEE").andExpect(status().isOk());

        mockMvc.perform(get("/api/admin/ping").header("Authorization", bearer(user.token())))
                .andExpect(status().isForbidden());
    }

    @Test
    void aDisabledUserIsLockedOutAtOnceAndCanReturnWhenEnabled() throws Exception {
        Account admin = createAccount("boss", "ADMIN");
        Account user = createAccount("user", "EMPLOYEE");

        mockMvc.perform(get("/api/users/me").header("Authorization", bearer(user.token())))
                .andExpect(status().isOk());

        setActive(admin, user.id(), false).andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        mockMvc.perform(get("/api/users/me").header("Authorization", bearer(user.token())))
                .andExpect(status().isUnauthorized());

        setActive(admin, user.id(), true).andExpect(status().isOk());

        mockMvc.perform(get("/api/users/me").header("Authorization", bearer(user.token())))
                .andExpect(status().isOk());
    }

    @Test
    void anAdminCannotChangeOrDisableTheirOwnAccount() throws Exception {
        Account admin = createAccount("boss", "ADMIN");

        changeRole(admin, admin.id(), "EMPLOYEE").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("own role")));

        setActive(admin, admin.id(), false).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("own account")));
    }

    @Test
    void anUnknownUserIdGivesNotFound() throws Exception {
        Account admin = createAccount("boss", "ADMIN");

        changeRole(admin, 99999999L, "EMPLOYEE").andExpect(status().isNotFound());
    }

    @Test
    void aRoleChangeIsWrittenToTheAuditLog() throws Exception {
        Account admin = createAccount("boss", "ADMIN");
        Account user = createAccount("user", "EMPLOYEE");

        changeRole(admin, user.id(), "SUPPORT_ENGINEER").andExpect(status().isOk());

        Integer rows = jdbc.queryForObject(
                "select count(*) from audit_logs where action = 'USER_ROLE_CHANGED' and details = ?",
                Integer.class, user.email() + ": EMPLOYEE -> SUPPORT_ENGINEER");
        assertThat(rows).isEqualTo(1);
    }

    // ---------- helpers ----------

    private org.springframework.test.web.servlet.ResultActions changeRole(
            Account admin, long userId, String role) throws Exception {
        return mockMvc.perform(patch("/api/admin/users/{id}/role", userId)
                .header("Authorization", bearer(admin.token()))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"role\": \"" + role + "\"}"));
    }

    private org.springframework.test.web.servlet.ResultActions setActive(
            Account admin, long userId, boolean active) throws Exception {
        return mockMvc.perform(patch("/api/admin/users/{id}/active", userId)
                .header("Authorization", bearer(admin.token()))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"active\": " + active + "}"));
    }

    private Account createAccount(String prefix, String role) throws Exception {
        String email = prefix + "-" + UUID.randomUUID().toString().substring(0, 8) + "@test.local";

        String registered = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName": "Test %s", "email": "%s", "password": "%s"}
                                """.formatted(prefix, email, PASSWORD)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(registered, "$.id")).longValue();

        if (!"EMPLOYEE".equals(role)) {
            jdbc.update("update users set role = ? where email = ?", role, email);
        }

        String loggedIn = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "%s"}
                                """.formatted(email, PASSWORD)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(loggedIn, "$.token");

        return new Account(id, email, token);
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }
}