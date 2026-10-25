package com.scaler.ecom.user.exception;

public class CurrentPasswordMismatchException extends RuntimeException {
    public CurrentPasswordMismatchException() {
        super("Current password is incorrect");
    }
}
