package dev.commerceflow.identity_service.dtos;

public record LoginResponse(
        String accessToken,
        String tokenType,
        long expiresIn
) {
}
