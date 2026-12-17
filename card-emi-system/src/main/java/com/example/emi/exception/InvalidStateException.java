package com.example.emi.exception;

/** The request is valid but conflicts with the current state (e.g. instalment already paid). */
public class InvalidStateException extends RuntimeException {
    public InvalidStateException(String message) { super(message); }
}
