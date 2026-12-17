package com.riderfoods.auth;

import com.riderfoods.RiderFoodsApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(
    classes = RiderFoodsApplication.class,
    properties = {
        "spring.datasource.url=jdbc:h2:mem:riderfoods-test;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.flyway.enabled=true"
    }
)
@AutoConfigureMockMvc
class RegistrationIntegrationTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserAccountRepository repository;

    @Test
    void registrationPersistsNormalizedPhoneAndPendingStatuses() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"  Rider Test  ","phone":"+919876543210","password":"correct-horse-battery","role":"RIDER"}
                    """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.name", is("Rider Test")))
            .andExpect(jsonPath("$.phone", is("9876543210")))
            .andExpect(jsonPath("$.role", is("RIDER")))
            .andExpect(jsonPath("$.registrationStatus", is("PENDING_VERIFICATION")))
            .andExpect(jsonPath("$.identityStatus", is("NOT_STARTED")))
            .andExpect(jsonPath("$.passwordHash").doesNotExist())
            .andExpect(header().string("Set-Cookie", containsString("HttpOnly")));

        UserAccount saved = repository.findByPhoneAndRole("9876543210", AccountRole.RIDER).orElseThrow();
        org.junit.jupiter.api.Assertions.assertEquals("Rider Test", saved.getFullName());
        org.junit.jupiter.api.Assertions.assertNotEquals("correct-horse-battery", saved.getPasswordHash());
        org.junit.jupiter.api.Assertions.assertTrue(saved.getPasswordHash().startsWith("$2a$12$"));
    }

    @Test
    void duplicatePhoneAndRoleIsRejected() throws Exception {
        String request = """
            {"name":"First Rider","phone":"9876543211","password":"correct-horse-battery","role":"RIDER"}
            """;

        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(request))
            .andExpect(status().isCreated());

        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(request))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.error", is("account_exists")));
    }

    @Test
    void invalidRegistrationDetailsReturnFieldErrors() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":" ","phone":"123","role":"RIDER"}
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error", is("validation_failed")))
            .andExpect(jsonPath("$.fields.name").exists())
            .andExpect(jsonPath("$.fields.phone").exists())
            .andExpect(jsonPath("$.fields.password").exists());
    }

    @Test
    void loginCreatesHttpOnlySessionThatCanBeReadAndRevoked() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"Login Rider","phone":"9876543212","password":"correct-horse-battery","role":"RIDER"}
                    """))
            .andExpect(status().isCreated());

        MockHttpServletResponse loginResponse = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"phone":"+919876543212","password":"correct-horse-battery","role":"RIDER"}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name", is("Login Rider")))
            .andExpect(header().string("Set-Cookie", containsString("HttpOnly")))
            .andReturn()
            .getResponse();
        jakarta.servlet.http.Cookie sessionCookie = loginResponse.getCookie("rider_foods_session");
        org.junit.jupiter.api.Assertions.assertNotNull(sessionCookie);

        mockMvc.perform(get("/api/auth/session").cookie(sessionCookie))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.authenticated", is(true)))
            .andExpect(jsonPath("$.localPreview", is(false)))
            .andExpect(jsonPath("$.account.phone", is("9876543212")));

        mockMvc.perform(post("/api/auth/logout").cookie(sessionCookie))
            .andExpect(status().isOk());

        mockMvc.perform(get("/api/auth/session").cookie(sessionCookie))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.authenticated", is(false)));
    }

    @Test
    void incorrectPasswordDoesNotRevealWhetherAccountExists() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"Password Rider","phone":"9876543213","password":"correct-horse-battery","role":"RIDER"}
                    """))
            .andExpect(status().isCreated());

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"phone":"9876543213","password":"incorrect-password","role":"RIDER"}
                    """))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.message", is("The mobile number or password is incorrect.")));

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"phone":"9876543214","password":"incorrect-password","role":"RIDER"}
                    """))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.message", is("The mobile number or password is incorrect.")));
    }

    @Test
    void riderApisUsePersistedSessionAndBlockUnverifiedAccounts() throws Exception {
        mockMvc.perform(get("/api/rider/profile"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.message", is("Please sign in to continue.")));

        MockHttpServletResponse registrationResponse = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"Pending Rider","phone":"9876543215","password":"correct-horse-battery","role":"RIDER"}
                    """))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse();
        jakarta.servlet.http.Cookie sessionCookie = registrationResponse.getCookie("rider_foods_session");
        org.junit.jupiter.api.Assertions.assertNotNull(sessionCookie);

        mockMvc.perform(get("/api/rider/profile").cookie(sessionCookie))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.message", containsString("verification")));
    }

    @Test
    void legacyApiRoutesStillUseTheSpringServletBridge() throws Exception {
        mockMvc.perform(get("/api/health"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status", is("ok")));

        mockMvc.perform(post("/api/auth/request-code"))
            .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/auth/local-otp/request-code")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"phone":"9876543210"}
                    """))
            .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/customer/auth/request-code")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .content("intent=login&phone=9876543210"))
            .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/admin/overview"))
            .andExpect(status().isNotFound());
    }
}
