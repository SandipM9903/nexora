
package com.nexora.identity.verification.service;

import com.nexora.identity.notification.service.EmailService;
import com.nexora.identity.user.domain.User;
import com.nexora.identity.verification.domain.EmailVerificationSession;
import com.nexora.identity.verification.domain.VerificationResult;
import com.nexora.identity.verification.repository.EmailVerificationSessionRepository;
import com.nexora.identity.verification.util.VerificationTokenGenerator;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Service
public class EmailVerificationService {

    private static final Duration OTP_VALIDITY =
            Duration.ofMinutes(5);

    private final EmailVerificationSessionRepository sessionRepository;
    private final VerificationTokenGenerator tokenGenerator;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final EmailVerificationTransactionService transactionService;

    public EmailVerificationService(
            EmailVerificationSessionRepository sessionRepository,
            VerificationTokenGenerator tokenGenerator,
            PasswordEncoder passwordEncoder,
            EmailService emailService,
            EmailVerificationTransactionService transactionService
    ) {
        this.sessionRepository = sessionRepository;
        this.tokenGenerator = tokenGenerator;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
        this.transactionService = transactionService;
    }

    @Transactional
    public IssuedVerification createVerificationSession(User user) {

        // 1. Invalidate previous active verification sessions
        List<EmailVerificationSession> previousSessions =
                sessionRepository
                        .findAllByUser_IdAndVerifiedAtIsNullAndInvalidatedAtIsNull(
                                user.getId()
                        );

        previousSessions.forEach(
                EmailVerificationSession::invalidate
        );

        // 2. Generate OTP and session token
        String otp = tokenGenerator.generateOtp();

        String sessionToken =
                tokenGenerator.generateSessionToken();

        // 3. Hash both values
        String otpHash = passwordEncoder.encode(otp);

        String sessionTokenHash =
                tokenGenerator.hashSessionToken(sessionToken);

        // 4. Calculate expiry
        Instant expiresAt =
                Instant.now().plus(OTP_VALIDITY);

        // 5. Create verification session
        EmailVerificationSession session =
                new EmailVerificationSession(
                        user,
                        sessionTokenHash,
                        otpHash,
                        expiresAt
                );

        // 6. Persist the session
        sessionRepository.save(session);

        // 7. Send OTP through email
        emailService.sendVerificationEmail(
                user.getEmail(),
                otp
        );

        // 8. Return only the session token
        return new IssuedVerification(sessionToken);
    }

    public record IssuedVerification(
            String sessionToken
    ) {
    }

    public VerificationResult verifyEmail(
            String sessionToken,
            String otp
    ) {
        return transactionService.verify(sessionToken, otp);
    }
}
