package com.riderfoods.auth;

public final class RiderAccount {
    private final String name;
    private boolean kycComplete;

    RiderAccount(String name) {
        this.name = name;
    }

    public String getName() {
        return name;
    }

    public boolean isKycComplete() {
        return kycComplete;
    }

    void completeKyc() {
        kycComplete = true;
    }
}
