package com.nexora.identity.auth.validation;

import com.nexora.identity.auth.dto.RegisterRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PasswordMatchesValidatorTest {

    private PasswordMatchesValidator validator;

    @BeforeEach
    void setUp() {
        validator = new PasswordMatchesValidator();
    }

    @Test
    void shouldReturnTrueWhenPasswordsMatch() {
        RegisterRequest request = new RegisterRequest();

        request.setPassword("Password@123");
        request.setConfirmPassword("Password@123");

        boolean result = validator.isValid(request, null);

        assertTrue(result);
    }

    @Test
    void shouldReturnFalseWhenPasswordsDoNotMatch() {
        RegisterRequest request = new RegisterRequest();

        request.setPassword("Password@123");
        request.setConfirmPassword("Password@456");

        boolean result = validator.isValid(request, null);

        assertFalse(result);
    }

    @Test
    void shouldReturnTrueWhenRequestIsNull() {
        boolean result = validator.isValid(null, null);

        assertTrue(result);
    }

    @Test
    void shouldReturnTrueWhenPasswordFieldsAreNull() {
        RegisterRequest request = new RegisterRequest();

        request.setPassword(null);
        request.setConfirmPassword(null);

        boolean result = validator.isValid(request, null);

        assertTrue(result);
    }
}
