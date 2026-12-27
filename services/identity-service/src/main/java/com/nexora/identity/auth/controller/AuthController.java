package com.nexora.identity.auth.controller;

import com.nexora.identity.auth.dto.*;
import com.nexora.identity.auth.service.LoginService;
import com.nexora.identity.common.response.ApiResponse;
import com.nexora.identity.user.service.UserService;
import com.nexora.identity.verification.domain.VerificationResult;
import com.nexora.identity.verification.service.EmailVerificationService;

import com.nexora.identity.auth.dto.LoginRequest;
import com.nexora.identity.auth.dto.LoginResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final UserService userService;
    private final EmailVerificationService emailVerificationService;
    private final LoginService loginService;

    public AuthController(
            UserService userService,
            EmailVerificationService emailVerificationService,
            LoginService loginService
    ) {
        this.userService = userService;
        this.emailVerificationService = emailVerificationService;
        this.loginService = loginService;
    }

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<RegistrationResult>> register(
            @Valid @RequestBody RegisterRequest request
    ) {

        RegistrationResult result = userService.registerUser(
                request.getEmail(),
                request.getFirstName(),
                request.getLastName(),
                request.getPassword()
        );

        ApiResponse<RegistrationResult> response = new ApiResponse<>(
                true,
                "Registration successful. Please check your email for the verification OTP.",
                result,
                Instant.now(),
                List.of()
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/verify-email")
    public ResponseEntity<ApiResponse<VerificationResult>> verifyEmail(
            @Valid @RequestBody VerifyEmailRequest request
    ) {

        VerificationResult result =
                emailVerificationService.verifyEmail(
                        request.getSessionToken(),
                        request.getOtp()
                );

        boolean success =
                result == VerificationResult.VERIFIED
                        || result == VerificationResult.ALREADY_VERIFIED;

        HttpStatus status = switch (result) {
            case VERIFIED -> HttpStatus.OK;
            case INVALID_OTP -> HttpStatus.BAD_REQUEST;
            case MAX_ATTEMPTS_EXCEEDED -> HttpStatus.TOO_MANY_REQUESTS;
            case SESSION_EXPIRED -> HttpStatus.GONE;
            case SESSION_INVALID -> HttpStatus.BAD_REQUEST;
            case ALREADY_VERIFIED -> HttpStatus.OK;
        };

        ApiResponse<VerificationResult> response = new ApiResponse<>(
                success,
                getVerificationMessage(result),
                result,
                Instant.now(),
                List.of()
        );

        return ResponseEntity.status(status).body(response);
    }

    private String getVerificationMessage(VerificationResult result) {

        return switch (result) {
            case VERIFIED ->
                    "Email verified successfully. Your account is now active.";

            case INVALID_OTP ->
                    "Invalid OTP. Please try again.";

            case MAX_ATTEMPTS_EXCEEDED ->
                    "Maximum verification attempts exceeded. Please request a new OTP.";

            case SESSION_EXPIRED ->
                    "Verification session expired. Please request a new OTP.";

            case SESSION_INVALID ->
                    "Invalid verification session.";

            case ALREADY_VERIFIED ->
                    "Email is already verified.";
        };
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<LoginResponse>> login(
            @Valid @RequestBody LoginRequest request
    ) {

        LoginResponse loginResponse = loginService.login(request);

        ApiResponse<LoginResponse> response = new ApiResponse<>(
                true,
                "Login successful",
                loginResponse,
                Instant.now(),
                List.of()
        );

        return ResponseEntity.ok(response);
    }
}
