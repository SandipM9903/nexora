
CREATE TABLE email_verification_sessions (
                                             id UUID PRIMARY KEY,

                                             user_id UUID NOT NULL,

                                             session_token_hash VARCHAR(64) NOT NULL UNIQUE,

                                             otp_hash VARCHAR(255) NOT NULL,

                                             expires_at TIMESTAMPTZ NOT NULL,

                                             failed_attempts INTEGER NOT NULL DEFAULT 0,

                                             verified_at TIMESTAMPTZ,

                                             invalidated_at TIMESTAMPTZ,

                                             created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

                                             CONSTRAINT fk_email_verification_user
                                                 FOREIGN KEY (user_id)
                                                     REFERENCES users(id)
                                                     ON DELETE CASCADE,

                                             CONSTRAINT chk_failed_attempts
                                                 CHECK (failed_attempts >= 0),

                                             CONSTRAINT chk_verification_session_state
                                                 CHECK (
                                                     verified_at IS NULL
                                                         OR invalidated_at IS NULL
                                                     )
);

CREATE INDEX idx_email_verification_user_id
    ON email_verification_sessions(user_id);

CREATE INDEX idx_email_verification_expires_at
    ON email_verification_sessions(expires_at);
