-- Login/logout feature: password hash on users, revocable refresh tokens.
-- See docs/specs/auth-login.md, docs/decisions/004-jwt-authentication.md.
--
-- password_hash is added NOT NULL directly: no login flow has existed before this,
-- so `users` has no rows requiring a backfill. If that assumption is wrong, this
-- migration fails loudly rather than silently defaulting existing rows to an
-- unusable empty hash.

ALTER TABLE users
    ADD COLUMN password_hash VARCHAR(100) NOT NULL;

CREATE TABLE refresh_tokens (
    id BIGINT GENERATED ALWAYS AS IDENTITY,
    user_id BIGINT NOT NULL,
    token_hash VARCHAR(255) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_refresh_tokens PRIMARY KEY (id),
    CONSTRAINT fk_refresh_tokens_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT uq_refresh_tokens_token_hash UNIQUE (token_hash)
);

CREATE INDEX idx_refresh_tokens_user_id ON refresh_tokens (user_id);
