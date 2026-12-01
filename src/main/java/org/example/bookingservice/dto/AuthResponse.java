package org.example.bookingservice.dto;

public record AuthResponse(String email, String tokenType, String accessToken, long expiresIn) {
}
