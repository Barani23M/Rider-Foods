package com.riderfoods.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record LoginRequest(
    @NotBlank(message = "Enter your mobile number.")
    @Pattern(regexp = "^(?:\\+?91)?[6-9][0-9]{9}$", message = "Enter a valid 10-digit Indian mobile number.")
    String phone,
    @NotBlank(message = "Enter your password.")
    @Size(max = 72, message = "Password must be 72 characters or fewer.")
    String password,
    @NotNull(message = "Choose Rider or Customer.")
    AccountRole role
) {}
