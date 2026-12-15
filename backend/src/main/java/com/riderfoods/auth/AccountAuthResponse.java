package com.riderfoods.auth;

import java.time.Instant;

public record AccountAuthResponse(
    String id,
    String name,
    String phone,
    AccountRole role,
    RegistrationStatus registrationStatus,
    IdentityStatus identityStatus,
    Instant createdAt
) {
    public static AccountAuthResponse from(UserAccount account) {
        return new AccountAuthResponse(account.getId(), account.getFullName(), account.getPhone(), account.getRole(),
            account.getRegistrationStatus(), account.getIdentityStatus(), account.getCreatedAt());
    }
}
