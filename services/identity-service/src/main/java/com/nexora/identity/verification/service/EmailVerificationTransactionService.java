package com.nexora.identity.verification.service;

import com.nexora.identity.user.domain.AccountStatus;
import com.nexora.identity.verification.domain.EmailVerificationSession;
import com.nexora.identity.verification.domain.VerificationResult;
import com.nexora.identity.verification.repository.EmailVerificationSessionRepository;
import com.nexora.identity.verification.util.VerificationTokenGenerator;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EmailVerificationTransactionService {

    private final EmailVerificationSessionRepository sessionRepository;
    private final VerificationTokenGenerator tokenGenerator;
    private final PasswordEncoder passwordEncoder;

    public EmailVerificationTransactionService(
            EmailVerificationSessionRepository sessionRepository,
            VerificationTokenGenerator tokenGenerator,
            PasswordEncoder passwordEncoder
    ) {
        this.sessionRepository = sessionRepository;
        this.tokenGenerator = tokenGenerator;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public VerificationResult verify(
            String sessionToken,
            String otp
    ) {

        // 1. Hash the incoming session token
        String tokenHash =
                tokenGenerator.hashSessionToken(sessionToken);

        // 2. Find and lock the verification session
        EmailVerificationSession session =
                sessionRepository
                        .findBySessionTokenHashForUpdate(tokenHash)
                        .orElse(null);

        if (session == null) {
            return VerificationResult.SESSION_INVALID;
        }

        // 3. Check whether session is already verified
        if (session.isVerified()) {
            return VerificationResult.ALREADY_VERIFIED;
        }

        // 4. Check whether session is invalidated
        if (session.isInvalidated()) {
            return VerificationResult.SESSION_INVALID;
        }

        // 5. Check whether OTP has expired
        if (session.isExpired()) {
            session.invalidate();
            return VerificationResult.SESSION_EXPIRED;
        }

        // 6. Check maximum failed attempts
        if (session.hasExceededMaxAttempts()) {
            session.invalidate();
            return VerificationResult.MAX_ATTEMPTS_EXCEEDED;
        }

        // 7. Check associated user account status
        if (session.getUser().isEmailVerified()) {
            return VerificationResult.ALREADY_VERIFIED;
        }

        if (session.getUser().getAccountStatus()
                != AccountStatus.PENDING_VERIFICATION) {

            return VerificationResult.SESSION_INVALID;
        }

        // 8. Compare submitted OTP with stored BCrypt hash
        boolean otpMatches =
                passwordEncoder.matches(
                        otp,
                        session.getOtpHash()
                );

        // 9. Handle incorrect OTP
        if (!otpMatches) {

            session.incrementFailedAttempts();

            if (session.hasExceededMaxAttempts()) {
                session.invalidate();

                return VerificationResult.MAX_ATTEMPTS_EXCEEDED;
            }

            return VerificationResult.INVALID_OTP;
        }

        // 10. Mark verification session as verified
        session.markVerified();

        // 11. Activate user account
        session.getUser().activateAccount();

        // 12. Return successful verification result
        return VerificationResult.VERIFIED;
    }
}
