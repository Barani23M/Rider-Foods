package com.riderfoods.verification;

import com.riderfoods.api.ApiException;
import com.riderfoods.auth.AccountAuthResponse;
import com.riderfoods.auth.AccountAuthService;
import com.riderfoods.auth.AccountRole;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class ManualVerificationController {
    private static final String RIDER_SESSION_COOKIE = "rider_foods_session";
    private static final String ADMIN_SESSION_COOKIE = "rider_foods_review_admin";

    private final AccountAuthService accountAuthService;
    private final ManualRiderVerificationService verificationService;
    private final ManualReviewAdminAuthService adminAuthService;
    private final AdminControlService adminControlService;

    public ManualVerificationController(
        AccountAuthService accountAuthService,
        ManualRiderVerificationService verificationService,
        ManualReviewAdminAuthService adminAuthService,
        AdminControlService adminControlService
    ) {
        this.accountAuthService = accountAuthService;
        this.verificationService = verificationService;
        this.adminAuthService = adminAuthService;
        this.adminControlService = adminControlService;
    }

    @GetMapping("/rider/verification")
    public ResponseEntity<ManualRiderVerificationService.VerificationStatus> riderStatus(
        @CookieValue(name = RIDER_SESSION_COOKIE, required = false) String token
    ) {
        return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore())
            .body(verificationService.status(requireRider(token).id()));
    }

    @PostMapping(value = "/rider/verification", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ManualRiderVerificationService.VerificationStatus submit(
        @CookieValue(name = RIDER_SESSION_COOKIE, required = false) String token,
        @RequestParam String documentType,
        @RequestParam boolean consent,
        @RequestParam MultipartFile selfie,
        @RequestParam MultipartFile document
    ) {
        AccountAuthResponse rider = requireRider(token);
        return verificationService.submit(rider.id(), documentType, consent, selfie, document);
    }

    @PostMapping("/admin/manual-review/login")
    public Map<String, Boolean> adminLogin(
        @RequestBody AdminLoginRequest request,
        HttpServletRequest servletRequest,
        HttpServletResponse response
    ) {
        adminAuthService.login(request.username(), request.password(), servletRequest, response);
        return Map.of("authenticated", true);
    }

    @GetMapping("/admin/manual-review/session")
    public Map<String, Boolean> adminSession(
        @CookieValue(name = ADMIN_SESSION_COOKIE, required = false) String token
    ) {
        adminAuthService.requireAdmin(token);
        return Map.of("authenticated", true);
    }

    @GetMapping("/admin/control/summary")
    public ResponseEntity<AdminControlService.AdminSummary> adminSummary(
        @CookieValue(name = ADMIN_SESSION_COOKIE, required = false) String token
    ) {
        adminAuthService.requireAdmin(token);
        return noStore(adminControlService.summary());
    }

    @GetMapping("/admin/control/riders")
    public ResponseEntity<List<AdminControlService.RiderRow>> riders(
        @CookieValue(name = ADMIN_SESSION_COOKIE, required = false) String token
    ) {
        adminAuthService.requireAdmin(token);
        return noStore(adminControlService.riders());
    }

    @GetMapping("/admin/control/customers")
    public ResponseEntity<List<AdminControlService.CustomerRow>> customers(
        @CookieValue(name = ADMIN_SESSION_COOKIE, required = false) String token
    ) {
        adminAuthService.requireAdmin(token);
        return noStore(adminControlService.customers());
    }

    @PostMapping("/admin/control/accounts/{id}/enabled")
    public AdminControlService.AccountState accountEnabled(
        @CookieValue(name = ADMIN_SESSION_COOKIE, required = false) String token,
        @PathVariable String id,
        @RequestBody AccountEnabledRequest request
    ) {
        adminAuthService.requireAdmin(token);
        return adminControlService.setAccountEnabled(id, request.enabled());
    }

    @GetMapping("/admin/control/orders")
    public ResponseEntity<List<AdminControlService.OrderRow>> orders(
        @CookieValue(name = ADMIN_SESSION_COOKIE, required = false) String token
    ) {
        adminAuthService.requireAdmin(token);
        return noStore(adminControlService.orders());
    }

    @PostMapping("/admin/control/orders/{id}/cancel")
    public AdminControlService.OrderRow cancelOrder(
        @CookieValue(name = ADMIN_SESSION_COOKIE, required = false) String token,
        @PathVariable String id
    ) {
        adminAuthService.requireAdmin(token);
        return adminControlService.cancelOrder(id);
    }

    @GetMapping("/admin/control/restaurants")
    public ResponseEntity<List<AdminControlService.RestaurantRow>> restaurants(
        @CookieValue(name = ADMIN_SESSION_COOKIE, required = false) String token
    ) {
        adminAuthService.requireAdmin(token);
        return noStore(adminControlService.restaurants());
    }

    @PostMapping("/admin/control/restaurants/{id}/availability")
    public AdminControlService.RestaurantRow restaurantAvailability(
        @CookieValue(name = ADMIN_SESSION_COOKIE, required = false) String token,
        @PathVariable String id,
        @RequestBody RestaurantAvailabilityRequest request
    ) {
        adminAuthService.requireAdmin(token);
        return adminControlService.setRestaurantAvailability(id, request.open());
    }

    @PostMapping("/admin/manual-review/logout")
    public Map<String, Boolean> adminLogout(
        @CookieValue(name = ADMIN_SESSION_COOKIE, required = false) String token,
        HttpServletRequest request,
        HttpServletResponse response
    ) {
        adminAuthService.logout(token, request, response);
        return Map.of("ok", true);
    }

    @GetMapping("/admin/manual-review/submissions")
    public ResponseEntity<List<ManualRiderVerificationService.ReviewQueueItem>> submissions(
        @CookieValue(name = ADMIN_SESSION_COOKIE, required = false) String token
    ) {
        adminAuthService.requireAdmin(token);
        return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore())
            .body(verificationService.pendingReviews());
    }

    @GetMapping("/admin/manual-review/submissions/{id}/{image}")
    public ResponseEntity<byte[]> image(
        @CookieValue(name = ADMIN_SESSION_COOKIE, required = false) String token,
        @PathVariable String id,
        @PathVariable String image
    ) {
        adminAuthService.requireAdmin(token);
        if (!"selfie".equals(image) && !"document".equals(image)) {
            throw new ApiException(404, "Review image not found.");
        }
        ManualRiderVerificationService.ReviewImage reviewImage =
            verificationService.reviewImage(id, "selfie".equals(image));
        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType(reviewImage.contentType()))
            .cacheControl(CacheControl.noStore())
            .header("X-Content-Type-Options", "nosniff")
            .body(reviewImage.bytes());
    }

    @PostMapping("/admin/manual-review/submissions/{id}/decision")
    public ManualRiderVerificationService.VerificationStatus decision(
        @CookieValue(name = ADMIN_SESSION_COOKIE, required = false) String token,
        @PathVariable String id,
        @RequestBody ReviewDecisionRequest request
    ) {
        String reviewer = adminAuthService.requireAdmin(token);
        if (!"APPROVE".equals(request.decision()) && !"REJECT".equals(request.decision())) {
            throw new ApiException(400, "Choose approve or reject.");
        }
        return verificationService.decide(
            id,
            reviewer,
            "APPROVE".equals(request.decision()),
            request.contactConfirmed(),
            request.rejectionReason()
        );
    }

    private AccountAuthResponse requireRider(String token) {
        AccountAuthResponse account = accountAuthService.accountForSession(token);
        if (account.role() != AccountRole.RIDER) {
            throw new ApiException(403, "A rider account is required to submit verification.");
        }
        return account;
    }

    private static <T> ResponseEntity<T> noStore(T body) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);
    }

    public record AdminLoginRequest(String username, String password) {}
    public record ReviewDecisionRequest(String decision, boolean contactConfirmed, String rejectionReason) {}
    public record AccountEnabledRequest(boolean enabled) {}
    public record RestaurantAvailabilityRequest(boolean open) {}
}
