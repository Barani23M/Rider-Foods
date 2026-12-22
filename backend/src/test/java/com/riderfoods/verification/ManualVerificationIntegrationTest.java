package com.riderfoods.verification;

import com.riderfoods.RiderFoodsApplication;
import com.riderfoods.auth.AccountRole;
import com.riderfoods.auth.IdentityStatus;
import com.riderfoods.auth.RegistrationStatus;
import com.riderfoods.auth.UserAccountRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;

import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(
    classes = RiderFoodsApplication.class,
    properties = {
        "spring.datasource.url=jdbc:h2:mem:manual-review-test;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.flyway.enabled=true",
        "app.manual-review.username=review-admin",
        "app.manual-review.password=test-review-password",
        "app.manual-review.encryption-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="
    }
)
@AutoConfigureMockMvc
class ManualVerificationIntegrationTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserAccountRepository accounts;

    @Autowired
    private RiderVerificationSubmissionRepository submissions;

    @Test
    void riderCanSubmitEncryptedPhotosAndAdminCanApproveThenImagesAreRemoved() throws Exception {
        jakarta.servlet.http.Cookie riderCookie = registerRider("9876543201");
        byte[] image = pngImage();

        mockMvc.perform(multipart("/api/rider/verification")
                .file(new MockMultipartFile("selfie", "selfie.png", "image/png", image))
                .file(new MockMultipartFile("document", "document.png", "image/png", image))
                .param("documentType", "AADHAAR")
                .param("consent", "true")
                .cookie(riderCookie))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status", is("PENDING_REVIEW")));

        var rider = accounts.findByPhoneAndRole("9876543201", AccountRole.RIDER).orElseThrow();
        RiderVerificationSubmission submission =
            submissions.findFirstByRider_IdOrderBySubmittedAtDesc(rider.getId()).orElseThrow();
        assertNotEquals(image.length, submission.getSelfieCiphertext().length);
        assertFalse(java.util.Arrays.equals(image, submission.getSelfieCiphertext()));
        org.junit.jupiter.api.Assertions.assertEquals(IdentityStatus.PENDING_REVIEW, rider.getIdentityStatus());

        mockMvc.perform(get("/api/admin/manual-review/submissions"))
            .andExpect(status().isUnauthorized());

        MockHttpServletResponse login = mockMvc.perform(post("/api/admin/manual-review/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"username":"review-admin","password":"test-review-password"}
                    """))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse();
        jakarta.servlet.http.Cookie adminCookie = login.getCookie("rider_foods_review_admin");
        org.junit.jupiter.api.Assertions.assertNotNull(adminCookie);

        mockMvc.perform(get("/api/admin/manual-review/submissions").cookie(adminCookie))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[*].riderName", hasItem("Manual Review Rider")))
            .andExpect(jsonPath("$[*].riderPhone", hasItem("9876543201")));

        mockMvc.perform(get("/api/admin/manual-review/submissions/{id}/selfie", submission.getId())
                .cookie(adminCookie))
            .andExpect(status().isOk())
            .andExpect(content().contentType("image/png"))
            .andExpect(content().bytes(image));

        mockMvc.perform(post("/api/admin/manual-review/submissions/{id}/decision", submission.getId())
                .cookie(adminCookie)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"decision":"APPROVE","contactConfirmed":false}
                    """))
            .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/admin/manual-review/submissions/{id}/decision", submission.getId())
                .cookie(adminCookie)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"decision":"APPROVE","contactConfirmed":true}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status", is("APPROVED")));

        rider = accounts.findByPhoneAndRole("9876543201", AccountRole.RIDER).orElseThrow();
        org.junit.jupiter.api.Assertions.assertEquals(IdentityStatus.VERIFIED, rider.getIdentityStatus());
        org.junit.jupiter.api.Assertions.assertEquals(RegistrationStatus.VERIFIED, rider.getRegistrationStatus());
        submission = submissions.findById(submission.getId()).orElseThrow();
        assertNull(submission.getSelfieCiphertext());
        assertNull(submission.getDocumentCiphertext());
        mockMvc.perform(get("/api/admin/manual-review/submissions/{id}/selfie", submission.getId())
                .cookie(adminCookie))
            .andExpect(status().isNotFound());
    }

    @Test
    void photoSubmissionRequiresExplicitConsentAndRejectsUnsupportedMimePayloads() throws Exception {
        jakarta.servlet.http.Cookie riderCookie = registerRider("9876543202");
        byte[] image = pngImage();
        long countBefore = submissions.count();
        mockMvc.perform(multipart("/api/rider/verification")
                .file(new MockMultipartFile("selfie", "selfie.png", "image/png", image))
                .file(new MockMultipartFile("document", "document.png", "image/png", image))
                .param("documentType", "PAN")
                .param("consent", "false")
                .cookie(riderCookie))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message", is("Consent is required before submitting photos for manual review.")));

        mockMvc.perform(multipart("/api/rider/verification")
                .file(new MockMultipartFile("selfie", "selfie.png", "image/png", new byte[] {1, 2, 3}))
                .file(new MockMultipartFile("document", "document.png", "image/png", image))
                .param("documentType", "PAN")
                .param("consent", "true")
                .cookie(riderCookie))
            .andExpect(status().isBadRequest());
        assertEquals(countBefore, submissions.count());
    }

    @Test
    void rejectedSubmissionCanBeReplacedAndShowsTheReasonToTheRider() throws Exception {
        jakarta.servlet.http.Cookie riderCookie = registerRider("9876543203");
        jakarta.servlet.http.Cookie adminCookie = adminCookie();
        byte[] image = pngImage();
        MockMultipartFile selfie = new MockMultipartFile("selfie", "selfie.png", "image/png", image);
        MockMultipartFile document = new MockMultipartFile("document", "document.png", "image/png", image);

        mockMvc.perform(multipart("/api/rider/verification")
                .file(selfie)
                .file(document)
                .param("documentType", "PAN")
                .param("consent", "true")
                .cookie(riderCookie))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status", is("PENDING_REVIEW")));
        String riderId = accounts.findByPhoneAndRole("9876543203", AccountRole.RIDER).orElseThrow().getId();
        String submissionId = submissions.findFirstByRider_IdOrderBySubmittedAtDesc(riderId).orElseThrow().getId();

        mockMvc.perform(post("/api/admin/manual-review/submissions/{id}/decision", submissionId)
                .cookie(adminCookie)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"decision":"REJECT","contactConfirmed":false,"rejectionReason":"DOCUMENT_UNCLEAR"}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status", is("REJECTED")));
        mockMvc.perform(get("/api/rider/verification").cookie(riderCookie))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status", is("REJECTED")))
            .andExpect(jsonPath("$.rejectionReason", is("DOCUMENT_UNCLEAR")));

        mockMvc.perform(multipart("/api/rider/verification")
                .file(selfie)
                .file(document)
                .param("documentType", "PAN")
                .param("consent", "true")
                .cookie(riderCookie))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status", is("PENDING_REVIEW")));
        assertNull(submissions.findById(submissionId).orElseThrow().getSelfieCiphertext());
    }

    private jakarta.servlet.http.Cookie registerRider(String phone) throws Exception {
        MockHttpServletResponse response = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"Manual Review Rider","phone":"%s","password":"correct-horse-battery","role":"RIDER"}
                    """.formatted(phone)))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse();
        jakarta.servlet.http.Cookie cookie = response.getCookie("rider_foods_session");
        org.junit.jupiter.api.Assertions.assertNotNull(cookie);
        return cookie;
    }

    private jakarta.servlet.http.Cookie adminCookie() throws Exception {
        MockHttpServletResponse login = mockMvc.perform(post("/api/admin/manual-review/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"username":"review-admin","password":"test-review-password"}
                    """))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse();
        jakarta.servlet.http.Cookie cookie = login.getCookie("rider_foods_review_admin");
        org.junit.jupiter.api.Assertions.assertNotNull(cookie);
        return cookie;
    }

    private static byte[] pngImage() throws Exception {
        BufferedImage image = new BufferedImage(3, 3, BufferedImage.TYPE_INT_RGB);
        image.setRGB(1, 1, 0x336699);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        return output.toByteArray();
    }
}
