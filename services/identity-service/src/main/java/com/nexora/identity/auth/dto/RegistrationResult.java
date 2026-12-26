package com.nexora.identity.auth.dto;

public record RegistrationResult(
        RegisterResponse user,
        String sessionToken
) {
}