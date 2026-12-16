package com.riderfoods.auth;

public record AuthSessionResponse(
    boolean authenticated,
    AccountAuthResponse account,
    boolean localPreview,
    boolean localOtpEnabled
) {
    public static AuthSessionResponse signedOut(boolean localOtpEnabled) {
        return new AuthSessionResponse(false, null, false, localOtpEnabled);
    }

    public static AuthSessionResponse signedIn(UserAccount account, boolean localPreview, boolean localOtpEnabled) {
        return new AuthSessionResponse(true, AccountAuthResponse.from(account), localPreview, localOtpEnabled);
    }
}
