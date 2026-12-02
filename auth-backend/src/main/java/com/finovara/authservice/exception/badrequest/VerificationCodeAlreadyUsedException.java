package com.finovara.authservice.exception.badrequest;

public class VerificationCodeAlreadyUsedException extends RuntimeException {
    public VerificationCodeAlreadyUsedException(String message) {
        super(message);
    }
}
