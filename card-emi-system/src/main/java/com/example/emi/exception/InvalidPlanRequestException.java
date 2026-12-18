package com.example.emi.exception;

public class InvalidPlanRequestException extends RuntimeException {
    public InvalidPlanRequestException(String message) { super(message); }
}
