package com.riderfoods.rider;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.riderfoods.RiderFoodsApplication;
import com.riderfoods.auth.AccountSessionRepository;
import com.riderfoods.jobs.DeliveryJobRepository;
import com.riderfoods.marketplace.MarketplaceOrderRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(
    classes = RiderFoodsApplication.class,
    properties = {
        "spring.datasource.url=jdbc:h2:mem:riderfoods-dispatch-test;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.flyway.enabled=true"
    }
)
@AutoConfigureMockMvc
@ActiveProfiles("local")
class RiderDispatchIntegrationTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private DeliveryJobRepository jobs;

    @Autowired
    private MarketplaceOrderRepository orders;

    @Autowired
    private AccountSessionRepository sessions;

    @Test
    void customerOrderIsPersistedAndDispatchedToOneOnlineRider() throws Exception {
        jakarta.servlet.http.Cookie firstRider = createPreviewRider("9876543217", "First Rider");
        jakarta.servlet.http.Cookie secondRider = createPreviewRider("9876543218", "Second Rider");

        mockMvc.perform(post("/api/rider/availability").cookie(firstRider).param("online", "true"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.online", is(true)));
        mockMvc.perform(post("/api/rider/availability").cookie(secondRider).param("online", "true"))
            .andExpect(status().isOk());

        jakarta.servlet.http.Cookie customer = createDemoCustomerSession();
        MockHttpServletResponse orderResponse = mockMvc.perform(post("/api/customer/orders")
                .cookie(customer)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .content("restaurantId=rasa-kitchen&items=rasa-meals%3A1&address=Test+delivery+address"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status", is("CONFIRMED")))
            .andReturn()
            .getResponse();
        JsonNode orderJson = objectMapper.readTree(orderResponse.getContentAsString());
        String orderId = orderJson.get("id").asText();
        String jobId = "RF-DEL-" + orderId.substring(3);

        assertTrue(jobs.existsById(jobId));
        assertEquals(1, orders.count());

        mockMvc.perform(get("/api/rider/jobs").cookie(firstRider).param("filter", "available"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].id", is(jobId)));
        mockMvc.perform(get("/api/rider/jobs").cookie(secondRider).param("filter", "available"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].id", is(jobId)));

        mockMvc.perform(post("/api/rider/jobs/{jobId}/decline", jobId).cookie(firstRider))
            .andExpect(status().isOk());
        mockMvc.perform(get("/api/rider/jobs").cookie(firstRider).param("filter", "available"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$").isEmpty());
        mockMvc.perform(get("/api/rider/jobs").cookie(secondRider).param("filter", "available"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].id", is(jobId)));

        mockMvc.perform(post("/api/rider/jobs/{jobId}/accept", jobId).cookie(secondRider))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status", is("ASSIGNED")));
        mockMvc.perform(get("/api/rider/jobs").cookie(firstRider).param("filter", "active"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$").isEmpty());
        mockMvc.perform(get("/api/rider/jobs").cookie(secondRider).param("filter", "active"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].status", is("ASSIGNED")));
        mockMvc.perform(post("/api/rider/jobs/{jobId}/status", jobId)
                .cookie(firstRider)
                .param("status", "PICKED_UP"))
            .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/rider/jobs/{jobId}/status", jobId)
                .cookie(secondRider)
                .param("status", "PICKED_UP"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status", is("PICKED_UP")));
        mockMvc.perform(post("/api/rider/jobs/{jobId}/status", jobId)
                .cookie(secondRider)
                .param("status", "DELIVERED"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status", is("DELIVERED")));

        mockMvc.perform(get("/api/customer/orders").cookie(customer))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].status", is("DELIVERED")));
        mockMvc.perform(get("/api/rider/jobs").cookie(secondRider).param("filter", "completed"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].id", is(jobId)));

        mockMvc.perform(get("/api/rider/profile").cookie(secondRider))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalDeliveries", is(1)))
            .andExpect(jsonPath("$.deliveriesToday", is(1)));
        assertTrue(sessions.count() >= 4);
    }

    private jakarta.servlet.http.Cookie createPreviewRider(String phone, String name) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"%s","phone":"%s","password":"correct-horse-battery","role":"RIDER"}
                    """.formatted(name, phone)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.registrationStatus", is("PENDING_VERIFICATION")));

        mockMvc.perform(post("/api/auth/local-otp/request-code")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"phone":"%s"}
                    """.formatted(phone)))
            .andExpect(status().isOk());

        MockHttpServletResponse login = mockMvc.perform(post("/api/auth/local-otp/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"phone":"%s","code":"246810"}
                    """.formatted(phone)))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse();
        jakarta.servlet.http.Cookie cookie = login.getCookie("rider_foods_session");
        assertNotNull(cookie);
        return cookie;
    }

    private jakarta.servlet.http.Cookie createDemoCustomerSession() throws Exception {
        MockHttpServletResponse challenge = mockMvc.perform(post("/api/customer/auth/request-code")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .content("intent=login&phone=9876543210"))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse();
        String code = objectMapper.readTree(challenge.getContentAsString()).get("demoCode").asText();

        MockHttpServletResponse login = mockMvc.perform(post("/api/customer/auth/verify-code")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .content("intent=login&phone=9876543210&code=" + code))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse();
        jakarta.servlet.http.Cookie cookie = login.getCookie("customer_session");
        assertNotNull(cookie);
        return cookie;
    }
}
