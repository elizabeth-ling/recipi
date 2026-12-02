CREATE EXTENSION IF NOT EXISTS citext;

CREATE TABLE users (
    id               uuid        NOT NULL DEFAULT gen_random_uuid(),
    email            citext      NOT NULL,
    username         text        NOT NULL,
    display_name     text        NOT NULL,
    bio              text        NOT NULL DEFAULT '',
    avatar_media_id  uuid        NULL,
    password_hash    text        NOT NULL,
    ranking_version  integer     NOT NULL DEFAULT 0,
    created_at       timestamptz NOT NULL DEFAULT now(),
    updated_at       timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT users_pk PRIMARY KEY (id),
    CONSTRAINT users_email_uk UNIQUE (email),
    CONSTRAINT users_username_uk UNIQUE (username),
    CONSTRAINT users_username_ck CHECK (username ~ '^[a-z0-9_]{3,20}$'),
    CONSTRAINT users_email_ck CHECK (char_length(email) BETWEEN 3 AND 254 AND position('@' IN email) > 1),
    CONSTRAINT users_display_name_ck CHECK (char_length(display_name) BETWEEN 1 AND 50),
    CONSTRAINT users_bio_ck CHECK (char_length(bio) <= 280)
);

-- Prefix search on username (GET /api/users/search)
CREATE INDEX users_username_prefix_idx ON users (username text_pattern_ops);

CREATE TABLE refresh_tokens (
    id           uuid        NOT NULL DEFAULT gen_random_uuid(),
    user_id      uuid        NOT NULL,
    family_id    uuid        NOT NULL,
    token_hash   bytea       NOT NULL,
    expires_at   timestamptz NOT NULL,
    revoked_at   timestamptz NULL,
    replaced_by  uuid        NULL,
    user_agent   text        NULL,
    created_at   timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT refresh_tokens_pk PRIMARY KEY (id),
    CONSTRAINT refresh_tokens_user_fk FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT refresh_tokens_replaced_by_fk FOREIGN KEY (replaced_by) REFERENCES refresh_tokens (id) ON DELETE SET NULL,
    CONSTRAINT refresh_tokens_token_hash_uk UNIQUE (token_hash)
);

CREATE INDEX refresh_tokens_user_id_idx ON refresh_tokens (user_id);
CREATE INDEX refresh_tokens_family_id_idx ON refresh_tokens (family_id);
