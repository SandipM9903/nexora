package com.nexora.identity.auth.dto;

import com.nexora.identity.user.domain.AccountStatus;

import java.time.Instant;
import java.util.UUID;

public class RegisterResponse {

    private final UUID id;
    private final String email;
    private final String firstName;
    private final String lastName;
    private final AccountStatus accountStatus;
    private final Instant createdAt;

    public RegisterResponse(
            UUID id,
            String email,
            String firstName,
            String lastName,
            AccountStatus accountStatus,
            Instant createdAt
    ) {
        this.id = id;
        this.email = email;
        this.firstName = firstName;
        this.lastName = lastName;
        this.accountStatus = accountStatus;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public AccountStatus getAccountStatus() {
        return accountStatus;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
