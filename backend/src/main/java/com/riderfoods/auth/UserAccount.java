package com.riderfoods.auth;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "user_accounts", uniqueConstraints = {
    @UniqueConstraint(name = "uk_user_accounts_phone_role", columnNames = {"phone", "account_role"})
})
public class UserAccount {
    @Id
    @Column(length = 36, nullable = false, updatable = false)
    private String id = UUID.randomUUID().toString();

    @Column(name = "full_name", length = 80, nullable = false)
    private String fullName;

    @Column(length = 10, nullable = false)
    private String phone;

    @Column(name = "password_hash", length = 60)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_role", length = 16, nullable = false)
    private AccountRole role;

    @Enumerated(EnumType.STRING)
    @Column(name = "registration_status", length = 32, nullable = false)
    private RegistrationStatus registrationStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "identity_status", length = 24, nullable = false)
    private IdentityStatus identityStatus;

    @Column(name = "account_enabled", nullable = false)
    private boolean accountEnabled = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected UserAccount() {}

    public UserAccount(String fullName, String phone, String passwordHash, AccountRole role) {
        this.fullName = fullName;
        this.phone = phone;
        this.passwordHash = passwordHash;
        this.role = role;
        registrationStatus = RegistrationStatus.PENDING_VERIFICATION;
        identityStatus = IdentityStatus.NOT_STARTED;
    }

    public String getId() {
        return id;
    }

    public String getFullName() {
        return fullName;
    }

    public String getPhone() {
        return phone;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public AccountRole getRole() {
        return role;
    }

    public RegistrationStatus getRegistrationStatus() {
        return registrationStatus;
    }

    public IdentityStatus getIdentityStatus() {
        return identityStatus;
    }

    public boolean isAccountEnabled() {
        return accountEnabled;
    }

    public void setAccountEnabled(boolean accountEnabled) {
        this.accountEnabled = accountEnabled;
    }

    public void approveManualVerification() {
        registrationStatus = RegistrationStatus.VERIFIED;
        identityStatus = IdentityStatus.VERIFIED;
    }

    public void rejectManualVerification() {
        identityStatus = IdentityStatus.REJECTED;
    }

    public void setIdentityStatus(IdentityStatus identityStatus) {
        this.identityStatus = identityStatus;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
