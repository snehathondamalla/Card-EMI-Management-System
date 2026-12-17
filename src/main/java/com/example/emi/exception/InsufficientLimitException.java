package com.example.emi.exception;

public class InsufficientLimitException extends RuntimeException {
    public InsufficientLimitException(String message) { super(message); }
}
