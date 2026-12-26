
package com.nexora.identity.verification.repository;

import com.nexora.identity.verification.domain.EmailVerificationSession;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EmailVerificationSessionRepository
        extends JpaRepository<EmailVerificationSession, UUID> {

    Optional<EmailVerificationSession> findBySessionTokenHash(
            String sessionTokenHash
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
           SELECT s
           FROM EmailVerificationSession s
           WHERE s.sessionTokenHash = :tokenHash
           """)
    Optional<EmailVerificationSession> findBySessionTokenHashForUpdate(
            @Param("tokenHash") String tokenHash
    );

    List<EmailVerificationSession>
    findAllByUser_IdAndVerifiedAtIsNullAndInvalidatedAtIsNull(
            UUID userId
    );
}
