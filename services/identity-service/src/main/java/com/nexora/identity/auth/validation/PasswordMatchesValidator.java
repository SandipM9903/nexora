package com.nexora.identity.auth.validation;

import com.nexora.identity.auth.dto.RegisterRequest;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class PasswordMatchesValidator
        implements ConstraintValidator<PasswordMatches, RegisterRequest> {

    @Override
    public boolean isValid(
            RegisterRequest request,
            ConstraintValidatorContext context
    ) {

        if (request == null) {
            return true;
        }

        if (request.getPassword() == null ||
                request.getConfirmPassword() == null) {
            return true;
        }

        return request.getPassword()
                .equals(request.getConfirmPassword());
    }
}
