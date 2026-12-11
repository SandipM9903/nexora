CREATE TABLE users (
                       id UUID PRIMARY KEY,

                       email VARCHAR(320) NOT NULL UNIQUE,

                       first_name VARCHAR(100) NOT NULL,

                       last_name VARCHAR(100) NOT NULL,

                       email_verified BOOLEAN NOT NULL DEFAULT FALSE,

                       account_status VARCHAR(30) NOT NULL
                                                       DEFAULT 'PENDING_VERIFICATION',

                       created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

                       updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

                       CONSTRAINT chk_users_account_status
                           CHECK (
                               account_status IN (
                                                  'PENDING_VERIFICATION',
                                                  'ACTIVE',
                                                  'SUSPENDED',
                                                  'LOCKED'
                                   )
                               )
);