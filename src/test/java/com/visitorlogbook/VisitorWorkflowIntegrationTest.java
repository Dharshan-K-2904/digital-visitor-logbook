package com.visitorlogbook;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.visitorlogbook.factory.UserFactoryRegistry;
import com.visitorlogbook.model.User;
import com.visitorlogbook.model.UserRole;
import com.visitorlogbook.model.VisitRequest;
import com.visitorlogbook.service.UserManagementService;
import com.visitorlogbook.service.VisitRequestService;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class VisitorWorkflowIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private UserManagementService userService;
    @Autowired private UserFactoryRegistry factoryRegistry;
    @Autowired private VisitRequestService visitService;

    @Test
    void mvcEntryPagesRemainPublicAndRolePagesRequireAuthentication() throws Exception {
        mockMvc.perform(get("/login")).andExpect(status().isOk());
        mockMvc.perform(get("/register")).andExpect(status().isOk());
        mockMvc.perform(get("/visitor/dashboard")).andExpect(status().is3xxRedirection());
    }

    @Test
    void publicRegistrationCreatesOnlyVisitorsAndStoresEncodedPasswords() throws Exception {
        String email = uniqueEmail();
        ApiSession csrf = csrf(null);
        mockMvc.perform(post("/api/v1/auth/register")
                        .session(csrf.session())
                        .header(csrf.headerName(), csrf.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"name":"Visitor One","email":"%s","password":"unique-long-password"}
                                """.formatted(email)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("VISITOR"))
                .andExpect(jsonPath("$.password").doesNotExist());

        String stored = jdbcTemplate.queryForObject(
                "SELECT password FROM users WHERE email=?", String.class, email);
        assertThat(stored).startsWith("$2");
        assertThat(stored).isNotEqualTo("unique-long-password");

        mockMvc.perform(post("/api/v1/auth/register")
                        .session(csrf.session())
                        .header(csrf.headerName(), csrf.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"name":"Visitor One","email":"%s","password":"unique-long-password"}
                                """.formatted(email)))
                .andExpect(status().isConflict());
    }

    @Test
    void mvcRegistrationCannotAssignPrivilegedRole() throws Exception {
        ApiSession csrf = csrf(null);
        String email = uniqueEmail();
        mockMvc.perform(post("/register")
                        .session(csrf.session())
                        .header(csrf.headerName(), csrf.token())
                        .param("name", "Visitor Two")
                        .param("email", email)
                        .param("password", "unique-long-password")
                        .param("role", "ADMIN"))
                .andExpect(status().is3xxRedirection());

        assertThat(userService.findByEmail(email).getRole()).isEqualTo(UserRole.VISITOR.name());
    }

    @Test
    void roleChecksAndCsrfProtectStateChangingRoutes() throws Exception {
        User visitor = createUser(UserRole.VISITOR);
        ApiSession visitorSession = login(visitor.getEmail(), "unique-long-password");

        mockMvc.perform(get("/api/v1/host/requests").session(visitorSession.session()))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/visitor/requests")
                        .session(visitorSession.session())
                        .param("limit", "101"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/visitor/requests")
                        .session(visitorSession.session())
                        .param("limit", "invalid"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/visitor/requests")
                        .session(visitorSession.session())
                        .contentType(APPLICATION_JSON)
                        .content(requestBody(createUser(UserRole.HOST).getId())))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/admin/dashboard"))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    void deactivatedAccountsLoseExistingSessions() throws Exception {
        User host = createUser(UserRole.HOST);
        ApiSession hostSession = login(host.getEmail(), "unique-long-password");
        userService.delete(host.getId());

        mockMvc.perform(get("/api/v1/host/requests").session(hostSession.session()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void hostCanTransitionOnlyOwnPendingRequestAndVisitorCannotActOnAnotherVisitorsRequest()
            throws Exception {
        User visitor = createUser(UserRole.VISITOR);
        User otherVisitor = createUser(UserRole.VISITOR);
        User host = createUser(UserRole.HOST);
        User otherHost = createUser(UserRole.HOST);
        VisitRequest request = submit(visitor, host);

        ApiSession otherHostSession = login(otherHost.getEmail(), "unique-long-password");
        mockMvc.perform(post("/api/v1/host/requests/{id}/approve", request.getId())
                        .session(otherHostSession.session())
                        .header(otherHostSession.headerName(), otherHostSession.token()))
                .andExpect(status().isConflict());
        assertThat(visitService.findById(request.getId()).getStatus()).isEqualTo("PENDING");

        ApiSession hostSession = login(host.getEmail(), "unique-long-password");
        mockMvc.perform(post("/api/v1/host/requests/{id}/approve", request.getId())
                        .session(hostSession.session())
                        .header(hostSession.headerName(), hostSession.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));
        ApiSession refreshedHostSession = csrf(hostSession.session());
        mockMvc.perform(post("/api/v1/host/requests/{id}/approve", request.getId())
                        .session(refreshedHostSession.session())
                        .header(refreshedHostSession.headerName(), refreshedHostSession.token()))
                .andExpect(status().isConflict());

        ApiSession otherVisitorSession = login(otherVisitor.getEmail(), "unique-long-password");
        mockMvc.perform(post("/api/v1/visitor/requests/{id}/check-in", request.getId())
                        .session(otherVisitorSession.session())
                        .header(otherVisitorSession.headerName(), otherVisitorSession.token()))
                .andExpect(status().isConflict());
        assertThat(visitService.findById(request.getId()).getStatus()).isEqualTo("APPROVED");
    }

    @Test
    void checkInAndCheckOutAreSingleUseTransitions() throws Exception {
        User visitor = createUser(UserRole.VISITOR);
        User host = createUser(UserRole.HOST);
        User security = createUser(UserRole.SECURITY);
        VisitRequest request = submit(visitor, host);
        assertThat(visitService.approve(request.getId(), host.getId())).isTrue();

        ApiSession securitySession = login(security.getEmail(), "unique-long-password");
        mockMvc.perform(post("/api/v1/security/requests/{id}/check-in", request.getId())
                        .session(securitySession.session())
                        .header(securitySession.headerName(), securitySession.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CHECKED_IN"));

        ApiSession afterCheckIn = csrf(securitySession.session());
        mockMvc.perform(post("/api/v1/security/requests/{id}/check-in", request.getId())
                        .session(afterCheckIn.session())
                        .header(afterCheckIn.headerName(), afterCheckIn.token()))
                .andExpect(status().isConflict());

        ApiSession beforeCheckOut = csrf(afterCheckIn.session());
        mockMvc.perform(post("/api/v1/security/requests/{id}/check-out", request.getId())
                        .session(beforeCheckOut.session())
                        .header(beforeCheckOut.headerName(), beforeCheckOut.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CHECKED_OUT"));

        assertThat(visitService.findById(request.getId()).getCheckOut()).isNotNull();
        assertThat(visitService.findById(request.getId()).getDurationMinutes()).isNotNegative();
    }

    private User createUser(UserRole role) {
        User user = factoryRegistry.create(
                "Test " + role.name(), uniqueEmail(), "unique-long-password", role);
        userService.save(user);
        return userService.findByEmail(user.getEmail());
    }

    private VisitRequest submit(User visitor, User host) {
        VisitRequest request = new VisitRequest();
        request.setVisitorId(visitor.getId());
        request.setHostId(host.getId());
        request.setPurpose("Integration test visit");
        request.setVisitDate(LocalDate.now());
        return visitService.submit(request);
    }

    private ApiSession login(String email, String password) throws Exception {
        ApiSession initial = csrf(null);
        mockMvc.perform(post("/api/v1/auth/login")
                        .session(initial.session())
                        .header(initial.headerName(), initial.token())
                        .contentType(APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginBody(email, password))))
                .andExpect(status().isOk());
        return csrf(initial.session());
    }

    private ApiSession csrf(HttpSession existingSession) throws Exception {
        var request = get("/api/v1/auth/csrf");
        if (existingSession != null) request.session((MockHttpSession) existingSession);
        MvcResult result = mockMvc.perform(request).andExpect(status().isOk()).andReturn();
        JsonNode response = objectMapper.readTree(result.getResponse().getContentAsString());
        return new ApiSession(
                (MockHttpSession) result.getRequest().getSession(false),
                response.get("headerName").asText(),
                response.get("token").asText());
    }

    private String requestBody(Long hostId) {
        return """
                {"hostId":%d,"purpose":"Project meeting","visitDate":"%s"}
                """.formatted(hostId, LocalDate.now().plusDays(1));
    }

    private static String uniqueEmail() {
        return UUID.randomUUID() + "@example.test";
    }

    private record ApiSession(MockHttpSession session, String headerName, String token) {
    }

    private record LoginBody(String email, String password) {
    }
}
