package com.riderfoods.auth;

import com.riderfoods.RiderFoodsApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(
    classes = RiderFoodsApplication.class,
    properties = {
        "spring.datasource.url=jdbc:h2:mem:riderfoods-local-otp-test;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.flyway.enabled=true"
    }
)
@AutoConfigureMockMvc
@ActiveProfiles("local")
class LocalOtpIntegrationTest {
    @Autowired
    private MockMvc mockMvc;

    @Test
    void localOtpCreatesPreviewSessionWithoutChangingVerificationStatus() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"OTP Preview Rider","phone":"9876543216","password":"correct-horse-battery","role":"RIDER"}
                    """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.registrationStatus", is("PENDING_VERIFICATION")))
            .andExpect(jsonPath("$.identityStatus", is("NOT_STARTED")));

        mockMvc.perform(post("/api/auth/local-otp/request-code")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"phone":"9876543216"}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.devCode", is("246810")))
            .andExpect(jsonPath("$.localOnly", is(true)));

        MockHttpServletResponse loginResponse = mockMvc.perform(post("/api/auth/local-otp/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"phone":"9876543216","code":"246810"}
                    """))
            .andExpect(status().isOk())
            .andExpect(cookie().exists("rider_foods_session"))
            .andReturn()
            .getResponse();
        jakarta.servlet.http.Cookie sessionCookie = loginResponse.getCookie("rider_foods_session");
        org.junit.jupiter.api.Assertions.assertNotNull(sessionCookie);

        mockMvc.perform(get("/api/auth/session").cookie(sessionCookie))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.localPreview", is(true)))
            .andExpect(jsonPath("$.localOtpEnabled", is(true)))
            .andExpect(jsonPath("$.account.registrationStatus", is("PENDING_VERIFICATION")))
            .andExpect(jsonPath("$.account.identityStatus", is("NOT_STARTED")));

        mockMvc.perform(get("/api/rider/profile").cookie(sessionCookie))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.online", is(false)));
    }
}
