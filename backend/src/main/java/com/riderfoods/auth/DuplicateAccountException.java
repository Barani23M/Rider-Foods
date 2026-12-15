package com.riderfoods.auth;

public final class DuplicateAccountException extends RuntimeException {
    public DuplicateAccountException() {
        super("An account already exists for this mobile number and role.");
    }
}
