package com.riderfoods.auth;

public record AuthSessionResponse(boolean authenticated, AccountAuthResponse account) {
    public static AuthSessionResponse signedOut() {
        return new AuthSessionResponse(false, null);
    }

    public static AuthSessionResponse signedIn(UserAccount account) {
        return new AuthSessionResponse(true, AccountAuthResponse.from(account));
    }
}
