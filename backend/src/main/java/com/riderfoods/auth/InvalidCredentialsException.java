package com.riderfoods.auth;

public final class InvalidCredentialsException extends RuntimeException {
    public InvalidCredentialsException() {
        super("The mobile number or password is incorrect.");
    }
}
