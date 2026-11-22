-- Bumped when a user's credentials change, which invalidates every access token issued before.
ALTER TABLE app_user ADD COLUMN token_version integer NOT NULL DEFAULT 0;

CREATE SEQUENCE refresh_token_seq START WITH 1 INCREMENT BY 50;

-- Only the SHA-256 hash of a refresh token is stored.
CREATE TABLE refresh_token (
    id bigint NOT NULL PRIMARY KEY,
    user_id bigint NOT NULL REFERENCES app_user (user_id) ON DELETE CASCADE,
    token_hash varchar(64) NOT NULL,
    created_at timestamp(6) with time zone NOT NULL,
    expires_at timestamp(6) with time zone NOT NULL,
    revoked_at timestamp(6) with time zone,
    CONSTRAINT uq_refresh_token_hash UNIQUE (token_hash)
);

CREATE INDEX idx_refresh_token_user ON refresh_token (user_id);
CREATE INDEX idx_refresh_token_expires_at ON refresh_token (expires_at);
