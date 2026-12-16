package com.riderfoods.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record LocalOtpLoginRequest(
    @NotBlank(message = "Enter your mobile number.")
    @Pattern(regexp = "^(?:\\+?91)?[6-9][0-9]{9}$", message = "Enter a valid 10-digit Indian mobile number.")
    String phone,
    @NotBlank(message = "Enter the local test code.")
    @Size(min = 6, max = 6, message = "The local test code must contain 6 digits.")
    @Pattern(regexp = "[0-9]{6}", message = "The local test code must contain 6 digits.")
    String code
) {}
