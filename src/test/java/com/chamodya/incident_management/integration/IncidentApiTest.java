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
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
class IncidentApiTest extends AbstractIntegrationTest {

    private static final String PASSWORD = "Password123";

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbc;

    // ---------- registration and login ----------

    @Test
    void registerThenLoginReturnsATokenAndNeverExposesThePassword() throws Exception {
        String email = uniqueEmail("nimal");

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson("Nimal Perera", email)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("EMPLOYEE"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.password").doesNotExist());

        String token = login(email);
        assertThat(token).startsWith("eyJ");
        assertThat(token.split("\\.")).hasSize(3);
    }

    @Test
    void registeringTheSameEmailTwiceIsRefused() throws Exception {
        String email = uniqueEmail("dup");
        register("First User", email);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson("Second User", email)))
                .andExpect(status().isConflict());
    }

    @Test
    void aTooShortPasswordIsRejectedWithAClearMessage() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName": "Short Pass", "email": "%s", "password": "abc"}
                                """.formatted(uniqueEmail("short"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("password")));
    }

    @Test
    void aWrongPasswordIsRefusedAndWrittenToTheAuditLog() throws Exception {
        String email = uniqueEmail("wrong");
        register("Wrong Pass", email);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "NotTheRightOne1"}
                                """.formatted(email)))
                .andExpect(status().isUnauthorized());

        Integer logged = jdbc.queryForObject(
                "select count(*) from audit_logs where action = 'LOGIN_FAILED' and details = ?",
                Integer.class, "Failed login for " + email);
        assertThat(logged).isEqualTo(1);
    }

    // ---------- access rules ----------

    @Test
    void aRequestWithoutATokenIsRefused() throws Exception {
        mockMvc.perform(get("/api/incidents"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void anEmployeeIsRefusedAtTheAdminDoorAndAnAdminIsAllowed() throws Exception {
        String employeeEmail = uniqueEmail("emp");
        register("Plain Employee", employeeEmail);
        String employeeToken = login(employeeEmail);

        mockMvc.perform(get("/api/admin/ping").header("Authorization", bearer(employeeToken)))
                .andExpect(status().isForbidden());

        String adminEmail = uniqueEmail("admin");
        register("Some Admin", adminEmail);
        setRole(adminEmail, "ADMIN");
        String adminToken = login(adminEmail);

        mockMvc.perform(get("/api/admin/ping").header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk());
    }

    // ---------- full incident life ----------

    @Test
    void fullIncidentLifecycleFromReportToResolution() throws Exception {
        String marker = UUID.randomUUID().toString().substring(0, 8);

        String reporterEmail = uniqueEmail("reporter");
        register("Reporter", reporterEmail);
        String reporterToken = login(reporterEmail);

        String outsiderEmail = uniqueEmail("outsider");
        register("Outsider", outsiderEmail);
        String outsiderToken = login(outsiderEmail);

        String adminEmail = uniqueEmail("boss");
        register("Boss", adminEmail);
        setRole(adminEmail, "ADMIN");
        String adminToken = login(adminEmail);

        String engineerEmail = uniqueEmail("engineer");
        long engineerId = register("Engineer", engineerEmail);
        setRole(engineerEmail, "SUPPORT_ENGINEER");
        String engineerToken = login(engineerEmail);

        // 1. the employee reports an incident: it starts OPEN and unassigned
        String created = mockMvc.perform(post("/api/incidents")
                        .header("Authorization", bearer(reporterToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "Flow test %s", "description": "Created by the test.", "priority": "HIGH"}
                                """.formatted(marker)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.assignee").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        long incidentId = ((Number) JsonPath.read(created, "$.id")).longValue();

        // 2. starting work before anyone is assigned is refused
        mockMvc.perform(patch("/api/incidents/{id}/status", incidentId)
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"IN_PROGRESS\"}"))
                .andExpect(status().isBadRequest());

        // 3. the employee cannot assign
        mockMvc.perform(put("/api/incidents/{id}/assignee", incidentId)
                        .header("Authorization", bearer(reporterToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assigneeId\": " + engineerId + "}"))
                .andExpect(status().isForbidden());

        // 4. the admin assigns the engineer
        mockMvc.perform(put("/api/incidents/{id}/assignee", incidentId)
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assigneeId\": " + engineerId + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignee.email").value(engineerEmail));

        // 5. the assigned engineer starts work
        mockMvc.perform(patch("/api/incidents/{id}/status", incidentId)
                        .header("Authorization", bearer(engineerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"IN_PROGRESS\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        // 6. an illegal jump is refused
        mockMvc.perform(patch("/api/incidents/{id}/status", incidentId)
                        .header("Authorization", bearer(engineerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"CLOSED\"}"))
                .andExpect(status().isBadRequest());

        // 7. the engineer resolves it and resolvedAt is filled
        mockMvc.perform(patch("/api/incidents/{id}/status", incidentId)
                        .header("Authorization", bearer(engineerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"RESOLVED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"))
                .andExpect(jsonPath("$.resolvedAt").isNotEmpty());

        // 8. the timeline holds exactly the 4 things that really happened
        mockMvc.perform(get("/api/incidents/{id}/activity", incidentId)
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[*].type", containsInAnyOrder(
                        "INCIDENT_CREATED", "ASSIGNED", "STATUS_CHANGED", "STATUS_CHANGED")));

        // 9. an unrelated employee can neither open the incident nor find it by search
        mockMvc.perform(get("/api/incidents/{id}", incidentId)
                        .header("Authorization", bearer(outsiderToken)))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/incidents").param("keyword", marker)
                        .header("Authorization", bearer(outsiderToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        mockMvc.perform(get("/api/incidents").param("keyword", marker)
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    // ---------- helpers ----------

    private String uniqueEmail(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8) + "@test.local";
    }

    private String registerJson(String fullName, String email) {
        return """
                {"fullName": "%s", "email": "%s", "password": "%s"}
                """.formatted(fullName, email, PASSWORD);
    }

    private long register(String fullName, String email) throws Exception {
        String body = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson(fullName, email)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private String login(String email) throws Exception {
        String body = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "%s"}
                                """.formatted(email, PASSWORD)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.token");
    }

    private void setRole(String email, String role) {
        jdbc.update("update users set role = ? where email = ?", role, email);
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }
}