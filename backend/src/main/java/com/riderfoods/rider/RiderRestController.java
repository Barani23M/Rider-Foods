package com.riderfoods.rider;

import com.riderfoods.api.ApiException;
import com.riderfoods.auth.AccountAuthResponse;
import com.riderfoods.auth.AccountAuthService;
import com.riderfoods.auth.AccountRole;
import com.riderfoods.auth.IdentityStatus;
import com.riderfoods.auth.RegistrationStatus;
import com.riderfoods.jobs.PartnerJob;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/rider")
public class RiderRestController {
    private final AccountAuthService accountAuthService;
    private final RiderDispatchService riderDispatchService;
    private final Environment environment;

    public RiderRestController(
        AccountAuthService accountAuthService,
        RiderDispatchService riderDispatchService,
        Environment environment
    ) {
        this.accountAuthService = accountAuthService;
        this.riderDispatchService = riderDispatchService;
        this.environment = environment;
    }

    @GetMapping(value = "/profile", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<String> profile(
        @CookieValue(name = "rider_foods_session", required = false) String token
    ) {
        AccountAuthResponse account = requireVerifiedRider(token);
        return json(riderDispatchService.profileJson(account.id(), account.name()));
    }

    @GetMapping(value = "/jobs", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<String> jobs(
        @CookieValue(name = "rider_foods_session", required = false) String token,
        @RequestParam(defaultValue = "available") String filter
    ) {
        AccountAuthResponse account = requireVerifiedRider(token);
        return json(riderDispatchService.jobsJson(account.id(), filter));
    }

    @PostMapping(value = "/availability", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<String> availability(
        @CookieValue(name = "rider_foods_session", required = false) String token,
        @RequestParam String online
    ) {
        AccountAuthResponse account = requireVerifiedRider(token);
        if (!"true".equals(online) && !"false".equals(online)) {
            throw new ApiException(400, "Availability must be true or false.");
        }
        riderDispatchService.setAvailability(account.id(), Boolean.parseBoolean(online));
        return json(riderDispatchService.profileJson(account.id(), account.name()));
    }

    @PostMapping(value = "/jobs/{jobId}/{action}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<String> jobAction(
        @CookieValue(name = "rider_foods_session", required = false) String token,
        @PathVariable String jobId,
        @PathVariable String action,
        @RequestParam(required = false) String status
    ) {
        AccountAuthResponse account = requireVerifiedRider(token);
        PartnerJob job = switch (action) {
            case "accept" -> riderDispatchService.accept(jobId, account.id());
            case "decline" -> riderDispatchService.decline(jobId, account.id());
            case "status" -> {
                if (!"PICKED_UP".equals(status) && !"DELIVERED".equals(status)) {
                    throw new ApiException(400, "Choose a valid delivery status.");
                }
                yield riderDispatchService.updateStatus(jobId, account.id(), status);
            }
            default -> throw new ApiException(404, "Job action not found.");
        };
        return json(job.toJson());
    }

    private AccountAuthResponse requireVerifiedRider(String token) {
        AccountAuthResponse account = accountAuthService.accountForSession(token);
        if (account.role() != AccountRole.RIDER) {
            throw new ApiException(403, "A rider account is required for delivery actions.");
        }
        if (environment.acceptsProfiles(Profiles.of("local")) && accountAuthService.isLocalPreviewSession(token)) {
            return account;
        }
        if (account.registrationStatus() != RegistrationStatus.VERIFIED
            || account.identityStatus() != IdentityStatus.VERIFIED) {
            throw new ApiException(403, "Complete phone and identity verification before activating rider services.");
        }
        return account;
    }

    private static ResponseEntity<String> json(String body) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(body);
    }
}
