package com.riderfoods.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegistrationRequest(
    @NotBlank(message = "Enter your full name.")
    @Size(min = 2, max = 80, message = "Name must be between 2 and 80 characters.")
    String name,
    @NotBlank(message = "Enter a mobile number.")
    @Pattern(regexp = "^(?:\\+?91)?[6-9][0-9]{9}$", message = "Enter a valid 10-digit Indian mobile number.")
    String phone,
    @NotBlank(message = "Create a password.")
    @Size(min = 10, max = 72, message = "Use a password between 10 and 72 characters.")
    String password,
    @NotNull(message = "Choose Rider or Customer.")
    AccountRole role
) {}
