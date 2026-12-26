
package com.nexora.identity.verification.domain;

import com.nexora.identity.user.domain.User;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "email_verification_sessions")
public class EmailVerificationSession {

    private static final int MAX_FAILED_ATTEMPTS = 5;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "session_token_hash", nullable = false, unique = true, length = 64)
    private String sessionTokenHash;

    @Column(name = "otp_hash", nullable = false, length = 255)
    private String otpHash;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "failed_attempts", nullable = false)
    private int failedAttempts = 0;

    @Column(name = "verified_at")
    private Instant verifiedAt;

    @Column(name = "invalidated_at")
    private Instant invalidatedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected EmailVerificationSession() {
        // Required by JPA
    }

    public EmailVerificationSession(
            User user,
            String sessionTokenHash,
            String otpHash,
            Instant expiresAt
    ) {
        this.user = user;
        this.sessionTokenHash = sessionTokenHash;
        this.otpHash = otpHash;
        this.expiresAt = expiresAt;
        this.failedAttempts = 0;
    }

    // Increment failed OTP attempts
    public void incrementFailedAttempts() {
        this.failedAttempts++;
    }

    // Check whether maximum attempts have been reached
    public boolean hasExceededMaxAttempts() {
        return this.failedAttempts >= MAX_FAILED_ATTEMPTS;
    }

    // Mark session as verified
    public void markVerified() {
        if (this.verifiedAt != null || this.invalidatedAt != null) {
            throw new IllegalStateException(
                    "Verification session is no longer active"
            );
        }

        this.verifiedAt = Instant.now();
    }

    // Invalidate active session
    public void invalidate() {
        if (this.verifiedAt == null && this.invalidatedAt == null) {
            this.invalidatedAt = Instant.now();
        }
    }

    // Check OTP expiry
    public boolean isExpired() {
        return !Instant.now().isBefore(this.expiresAt);
    }

    public boolean isVerified() {
        return this.verifiedAt != null;
    }

    public boolean isInvalidated() {
        return this.invalidatedAt != null;
    }

    public UUID getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public String getSessionTokenHash() {
        return sessionTokenHash;
    }

    public String getOtpHash() {
        return otpHash;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public int getFailedAttempts() {
        return failedAttempts;
    }

    public Instant getVerifiedAt() {
        return verifiedAt;
    }

    public Instant getInvalidatedAt() {
        return invalidatedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
