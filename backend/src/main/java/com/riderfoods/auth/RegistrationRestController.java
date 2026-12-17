package com.riderfoods.auth;

import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class RegistrationRestController {
    private final RegistrationService registrationService;
    private final AccountAuthService accountAuthService;

    public RegistrationRestController(RegistrationService registrationService, AccountAuthService accountAuthService) {
        this.registrationService = registrationService;
        this.accountAuthService = accountAuthService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AccountAuthResponse register(
        @Valid @RequestBody RegistrationRequest request,
        HttpServletRequest servletRequest,
        HttpServletResponse response,
        @Value("${app.local-preview.rider-access:false}") boolean localPreviewRiderAccess
    ) {
        registrationService.register(request);
        return accountAuthService.register(request, servletRequest, response, localPreviewRiderAccess);
    }

    @PostMapping("/login")
    public AccountAuthResponse login(
        @Valid @RequestBody LoginRequest request,
        HttpServletRequest servletRequest,
        HttpServletResponse response,
        @Value("${app.local-preview.rider-access:false}") boolean localPreviewRiderAccess
    ) {
        return accountAuthService.login(request, servletRequest, response, localPreviewRiderAccess);
    }

    @GetMapping("/session")
    public AuthSessionResponse session(
        @CookieValue(name = "rider_foods_session", required = false) String token,
        @Value("${app.local-otp.enabled:false}") boolean localOtpEnabled
    ) {
        return accountAuthService.currentSession(token, localOtpEnabled);
    }

    @PostMapping("/logout")
    public Map<String, Boolean> logout(
        @CookieValue(name = "rider_foods_session", required = false) String token,
        HttpServletRequest request,
        HttpServletResponse response
    ) {
        accountAuthService.logout(token, request, response);
        return Map.of("ok", true);
    }
}
