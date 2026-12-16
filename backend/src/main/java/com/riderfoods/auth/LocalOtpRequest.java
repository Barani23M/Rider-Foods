package com.riderfoods.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record LocalOtpRequest(
    @NotBlank(message = "Enter your mobile number.")
    @Pattern(regexp = "^(?:\\+?91)?[6-9][0-9]{9}$", message = "Enter a valid 10-digit Indian mobile number.")
    String phone
) {}
