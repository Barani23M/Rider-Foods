package com.riderfoods.auth;

import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("local")
@RequestMapping("/api/auth/local-otp")
public class LocalOtpController {
    private final LocalOtpService localOtpService;
    private final AccountAuthService accountAuthService;

    public LocalOtpController(LocalOtpService localOtpService, AccountAuthService accountAuthService) {
        this.localOtpService = localOtpService;
        this.accountAuthService = accountAuthService;
    }

    @PostMapping("/request-code")
    public LocalOtpChallengeResponse requestCode(@Valid @RequestBody LocalOtpRequest request) {
        return localOtpService.requestCode(request.phone());
    }

    @PostMapping("/login")
    public AccountAuthResponse login(
        @Valid @RequestBody LocalOtpLoginRequest request,
        HttpServletRequest servletRequest,
        HttpServletResponse response
    ) {
        localOtpService.verify(request.phone(), request.code());
        return accountAuthService.loginWithLocalOtp(request.phone(), servletRequest, response);
    }
}
