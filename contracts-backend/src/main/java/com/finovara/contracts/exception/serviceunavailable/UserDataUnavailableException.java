package com.finovara.contracts.exception.serviceunavailable;

public class UserDataUnavailableException extends RuntimeException {
    public UserDataUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
