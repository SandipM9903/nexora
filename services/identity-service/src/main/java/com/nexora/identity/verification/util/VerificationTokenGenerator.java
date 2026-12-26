package com.nexora.identity.verification.util;

import org.springframework.stereotype.Component;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;

@Component
public class VerificationTokenGenerator {

    private static final int OTP_LENGTH = 6;
    private static final int SESSION_TOKEN_BYTES = 32;

    private final SecureRandom secureRandom = new SecureRandom();

    public String generateOtp() {

        int otp = secureRandom.nextInt(1_000_000);

        return String.format("%06d", otp);
    }

    public String generateSessionToken() {

        byte[] randomBytes = new byte[SESSION_TOKEN_BYTES];

        secureRandom.nextBytes(randomBytes);

        return HexFormat.of().formatHex(randomBytes);
    }

    public String hashSessionToken(String sessionToken) {

        try {
            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            byte[] hashBytes = digest.digest(
                    sessionToken.getBytes(
                            java.nio.charset.StandardCharsets.UTF_8
                    )
            );

            return HexFormat.of().formatHex(hashBytes);

        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(
                    "SHA-256 algorithm is not available",
                    ex
            );
        }
    }
}
