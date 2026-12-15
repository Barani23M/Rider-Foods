package com.riderfoods.auth;

import java.time.Instant;

public record RegistrationResponse(
    String id,
    String name,
    String phone,
    AccountRole role,
    RegistrationStatus registrationStatus,
    IdentityStatus identityStatus,
    Instant createdAt
) {
    public static RegistrationResponse from(UserAccount account) {
        return new RegistrationResponse(account.getId(), account.getFullName(), account.getPhone(), account.getRole(),
            account.getRegistrationStatus(), account.getIdentityStatus(), account.getCreatedAt());
    }
}
