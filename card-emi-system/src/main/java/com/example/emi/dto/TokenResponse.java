package com.example.emi.dto;

public record TokenResponse(String accessToken, String tokenType, long expiresInSeconds) { }
