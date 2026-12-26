package com.nexora.identity.verification.domain;

public enum VerificationResult {

    VERIFIED,
    INVALID_OTP,
    MAX_ATTEMPTS_EXCEEDED,
    SESSION_EXPIRED,
    SESSION_INVALID,
    ALREADY_VERIFIED
}
