package com.devguard.api.auth;

import java.util.UUID;

import com.devguard.api.user.AppUser;
import com.devguard.api.user.AppUserRepository;
import com.devguard.api.user.AppUserPrincipal;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import com.devguard.api.testutil.TestConfigSecrets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class IdentityProjectIntegrationTest {

    @DynamicPropertySource
    static void testSecrets(DynamicPropertyRegistry registry) {
        registry.add("MONITOR_CONFIG_ENCRYPTION_KEY", TestConfigSecrets::monitorEncryptionKey);
    }

    private static final String PASSWORD = "T-" + UUID.randomUUID() + "-integration";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AppUserRepository users;

    @Autowired
    private IdentityService identityService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void registersWithBcryptAndNeverReturnsPasswordHash() throws Exception {
        String email = uniqueEmail();
        String request = registrationJson("Test User", email, PASSWORD);
        CsrfState csrf = csrf(null);

        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.name").value("Test User"))
                .andReturn();

        String responseBody = result.getResponse().getContentAsString();
        assertThat(responseBody).doesNotContain("password").doesNotContain("$2a$");
        AppUser stored = users.findByEmail(email).orElseThrow();
        assertThat(stored.getPasswordHash()).isNotEqualTo(PASSWORD).startsWith("$2");
        assertThat(passwordEncoder.matches(PASSWORD, stored.getPasswordHash())).isTrue();
    }

    @Test
    void rejectsDuplicateEmailWithoutRevealingPasswordData() throws Exception {
        String email = uniqueEmail();
        identityService.register(new RegistrationRequest("First User", email, PASSWORD));
        CsrfState csrf = csrf(null);

        mockMvc.perform(post("/api/auth/register")
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registrationJson("Second User", email.toUpperCase(), PASSWORD)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("An account with this email already exists."));
    }

    @Test
    void rejectsUnsafeRegistrationWithoutCsrfToken() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registrationJson("Test User", uniqueEmail(), PASSWORD)))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void supportsLoginCurrentUserAndLogoutWithSessionCsrf() throws Exception {
        String email = uniqueEmail();
        identityService.register(new RegistrationRequest("Session User", email, PASSWORD));
        MockHttpSession session = login(email, PASSWORD);
        SecurityContext savedContext = (SecurityContext) session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
        assertThat(savedContext).isNotNull();
        assertThat(((AppUserPrincipal) savedContext.getAuthentication().getPrincipal())
                .getPassword()).isNull();

        MvcResult meResult = mockMvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andReturn();
        assertThat(meResult.getResponse().getContentAsString()).doesNotContain("passwordHash").doesNotContain("$2a$");

        CsrfState csrf = csrf(session);
        mockMvc.perform(post("/api/auth/logout")
                        .session(session)
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void rejectsInvalidRegistrationInputWithConsistentFieldErrors() throws Exception {
        CsrfState csrf = csrf(null);
        String password = "short";

        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registrationJson("Test User", uniqueEmail(), password)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.password").exists())
                .andReturn();
        assertThat(result.getResponse().getContentAsString()).doesNotContain(password);
    }
    @Test
    void returnsGenericAuthenticationFailureForUnknownEmail() throws Exception {
        CsrfState csrf = csrf(null);
        mockMvc.perform(post("/api/auth/login")
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"missing@example.test\",\"password\":\"wrong-password\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password."));
    }

    @Test
    void enforcesProjectMembershipAndOwnerPermissions() throws Exception {
        String ownerEmail = uniqueEmail();
        String viewerEmail = uniqueEmail();
        String outsiderEmail = uniqueEmail();
        identityService.register(new RegistrationRequest("Project Owner", ownerEmail, PASSWORD));
        identityService.register(new RegistrationRequest("Project Viewer", viewerEmail, PASSWORD));
        identityService.register(new RegistrationRequest("Project Outsider", outsiderEmail, PASSWORD));

        MockHttpSession ownerSession = login(ownerEmail, PASSWORD);
        MockHttpSession viewerSession = login(viewerEmail, PASSWORD);
        MockHttpSession outsiderSession = login(outsiderEmail, PASSWORD);

        CsrfState ownerCsrf = csrf(ownerSession);
        MvcResult created = mockMvc.perform(post("/api/projects")
                        .session(ownerSession)
                        .cookie(ownerCsrf.cookie())
                        .header("X-XSRF-TOKEN", ownerCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Private project\",\"description\":\"Owner data\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Private project"))
                .andReturn();
        String projectId = JsonPath.read(created.getResponse().getContentAsString(), "$.id");

        ownerCsrf = csrf(ownerSession);
        mockMvc.perform(post("/api/projects/" + projectId + "/members")
                        .session(ownerSession)
                        .cookie(ownerCsrf.cookie())
                        .header("X-XSRF-TOKEN", ownerCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + viewerEmail + "\",\"role\":\"VIEWER\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("VIEWER"));

        mockMvc.perform(get("/api/projects/" + projectId).session(viewerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Private project"));
        mockMvc.perform(get("/api/projects").session(outsiderSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(0)));
        mockMvc.perform(get("/api/projects/" + projectId).session(outsiderSession))
                .andExpect(status().isNotFound());

        CsrfState viewerCsrf = csrf(viewerSession);
        mockMvc.perform(put("/api/projects/" + projectId)
                        .session(viewerSession)
                        .cookie(viewerCsrf.cookie())
                        .header("X-XSRF-TOKEN", viewerCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Attempted edit\",\"description\":\"\"}"))
                .andExpect(status().isForbidden());
        viewerCsrf = csrf(viewerSession);
        mockMvc.perform(delete("/api/projects/" + projectId)
                        .session(viewerSession)
                        .cookie(viewerCsrf.cookie())
                        .header("X-XSRF-TOKEN", viewerCsrf.token()))
                .andExpect(status().isForbidden());

        ownerCsrf = csrf(ownerSession);
        mockMvc.perform(put("/api/projects/" + projectId)
                        .session(ownerSession)
                        .cookie(ownerCsrf.cookie())
                        .header("X-XSRF-TOKEN", ownerCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Updated project\",\"description\":\"Updated\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Updated project"));

        ownerCsrf = csrf(ownerSession);
        mockMvc.perform(delete("/api/projects/" + projectId)
                        .session(ownerSession)
                        .cookie(ownerCsrf.cookie())
                        .header("X-XSRF-TOKEN", ownerCsrf.token()))
                .andExpect(status().isNoContent());
    }

    @Test
    void allowsCredentialedCorsFromConfiguredReactOrigin() throws Exception {
        mockMvc.perform(options("/api/projects")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "content-type,x-xsrf-token"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("Access-Control-Allow-Origin", "http://localhost:5173"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("Access-Control-Allow-Credentials", "true"));
    }
    @Test
    void protectsProjectRoutesFromAnonymousUsers() throws Exception {
        mockMvc.perform(get("/api/projects"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    private MockHttpSession login(String email, String password) throws Exception {
        CsrfState csrf = csrf(null);
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);
        assertThat(session).isNotNull();
        return session;
    }

    private CsrfState csrf(MockHttpSession session) throws Exception {
        MockHttpServletRequestBuilder request = get("/api/auth/csrf");
        if (session != null) {
            request.session(session);
        }
        MvcResult result = mockMvc.perform(request)
                .andExpect(status().isOk())
                .andReturn();
        Cookie cookie = result.getResponse().getCookie("XSRF-TOKEN");
        assertThat(cookie).isNotNull();
        assertThat(cookie.isHttpOnly()).isFalse();
        assertThat(cookie.getSecure()).isTrue();
        return new CsrfState(cookie, cookie.getValue());
    }

    private String registrationJson(String name, String email, String password) {
        return "{\"name\":\"" + name + "\",\"email\":\"" + email + "\",\"password\":\"" + password + "\"}";
    }

    private String uniqueEmail() {
        return UUID.randomUUID() + "@example.test";
    }

    private record CsrfState(Cookie cookie, String token) {
    }
}
