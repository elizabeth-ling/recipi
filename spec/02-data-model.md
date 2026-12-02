# 02 — Data model

PostgreSQL 16. All migrations live in `backend/src/main/resources/db/migration/` and are applied by Flyway on API startup. **The SQL below is authoritative**: copy each migration verbatim in the milestone that introduces it. Never edit a migration after it has been merged; add a new one.

## Conventions

- Table names: plural `snake_case`. Columns: `snake_case`. Constraint names: `<table>_<column(s)>_<pk|fk|uk|ck>`; index names `<table>_<columns>_idx`.
- Primary keys: `uuid DEFAULT gen_random_uuid()` (built into PG13+), except `messages.id` (`bigint` identity, D15).
- Timestamps: `timestamptz`, stored in UTC, default `now()`. `updated_at` is maintained by JPA `@PreUpdate`, not triggers.
- Soft deletes only where threads must survive (`posts`, `comments`): `deleted_at timestamptz NULL`. Everything else hard-deletes.
- Enumerations are `text` with a `CHECK` constraint (easier to evolve than Postgres enums). Java side uses `@Enumerated(EnumType.STRING)`.
- JSON columns are `jsonb`.
- Foreign keys to `users` use `ON DELETE CASCADE` (account deletion is not a feature, but tests clean up by deleting users).

## Entity-relationship overview

```mermaid
erDiagram
    users ||--o{ refresh_tokens : has
    users ||--o{ extension_tokens : has
    users ||--o{ media : uploads
    users ||--o{ user_recipes : saves
    recipes ||--o{ user_recipes : "saved as"
    users ||--o{ cook_logs : cooks
    user_recipes ||--o{ cook_logs : "cooked as"
    users ||--o{ ranking_sessions : runs
    users ||--o{ posts : authors
    recipes ||--o{ posts : about
    cook_logs ||--o| posts : "published as"
    posts ||--o{ likes : receives
    posts ||--o{ comments : receives
    comments ||--o{ comments : "replies"
    users ||--o{ follows : "follower/followee"
    conversations ||--|{ conversation_participants : has
    conversations ||--o{ messages : contains
    recipes ||--o{ messages : "shared in"
```

## Migration index

| File | Introduced in | Tables |
|---|---|---|
| `V1__users_and_auth.sql` | M02 | `users`, `refresh_tokens` |
| `V2__media.sql` | M03 | `media`; FK `users.avatar_media_id` |
| `V3__recipes_library_posts.sql` | M04 | `recipes`, `user_recipes`, `posts` |
| `V4__extension_tokens.sql` | M05 | `extension_tokens` |
| `V5__cooking_and_ranking.sql` | M06 | `cook_logs`, `ranking_sessions`; FK `posts.cook_log_id` |
| `V6__follows.sql` | M07 | `follows` |
| `V7__engagement.sql` | M09 | `likes`, `comments` |
| `V8__messaging.sql` | M10 | `conversations`, `conversation_participants`, `messages` |

M01, M08, M11, and M12 add no migrations.

---

## V1__users_and_auth.sql

```sql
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
```

Notes:
- `username` is stored lowercase; the API lowercases input before validation. The `CHECK` uses case-sensitive `~` so uppercase can never be stored.
- `ranking_version` increments every time the user's ranked list changes (insert, move, removal). Ranking sessions use it for optimistic concurrency (see `04-algorithms.md`).
- Reserved usernames (enforced in code, not SQL): `admin, api, app, auth, explore, extension, feed, help, library, login, logout, me, messages, new, posts, recipes, recipi, root, search, settings, signup, support, system, u, users, www`. (`search` is reserved because `GET /api/users/search` would shadow a user named `search`; ADR 0003.)

## V2__media.sql

```sql
CREATE TABLE media (
    id            uuid        NOT NULL DEFAULT gen_random_uuid(),
    owner_id      uuid        NOT NULL,
    purpose       text        NOT NULL,
    status        text        NOT NULL DEFAULT 'PENDING',
    content_type  text        NOT NULL,
    byte_size     integer     NOT NULL,
    width         integer     NULL,
    height        integer     NULL,
    created_at    timestamptz NOT NULL DEFAULT now(),
    ready_at      timestamptz NULL,
    CONSTRAINT media_pk PRIMARY KEY (id),
    CONSTRAINT media_owner_fk FOREIGN KEY (owner_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT media_purpose_ck CHECK (purpose IN ('AVATAR', 'COOK_PHOTO')),
    CONSTRAINT media_status_ck CHECK (status IN ('PENDING', 'READY', 'FAILED')),
    CONSTRAINT media_content_type_ck CHECK (content_type IN ('image/jpeg', 'image/png', 'image/webp')),
    CONSTRAINT media_byte_size_ck CHECK (byte_size BETWEEN 1 AND 10485760),
    CONSTRAINT media_ready_dims_ck CHECK (status <> 'READY' OR (width IS NOT NULL AND height IS NOT NULL AND ready_at IS NOT NULL))
);

CREATE INDEX media_owner_id_idx ON media (owner_id);
-- Cleanup job finds stale PENDING uploads
CREATE INDEX media_pending_created_at_idx ON media (created_at) WHERE status = 'PENDING';

ALTER TABLE users
    ADD CONSTRAINT users_avatar_media_fk FOREIGN KEY (avatar_media_id) REFERENCES media (id) ON DELETE SET NULL;
```

Object keys are derived, not stored: original upload `uploads/{id}`, processed `media/{id}/full.jpg`, `media/{id}/thumb.jpg`. `content_type` and `byte_size` describe the declared original; processed outputs are always JPEG.

## V3__recipes_library_posts.sql

```sql
CREATE TABLE recipes (
    id              uuid        NOT NULL DEFAULT gen_random_uuid(),
    canonical_url   text        NULL,
    source_domain   text        NULL,
    import_status   text        NOT NULL,
    title           text        NOT NULL,
    description     text        NULL,
    image_url       text        NULL,
    author_name     text        NULL,
    cuisines        text[]      NOT NULL DEFAULT '{}',
    categories      text[]      NOT NULL DEFAULT '{}',
    yield_text      text        NULL,
    prep_minutes    integer     NULL,
    cook_minutes    integer     NULL,
    total_minutes   integer     NULL,
    ingredients     jsonb       NOT NULL DEFAULT '[]'::jsonb,
    instructions    jsonb       NOT NULL DEFAULT '[]'::jsonb,
    raw_jsonld      jsonb       NULL,
    created_by      uuid        NOT NULL,
    completed_by    uuid        NULL,
    created_at      timestamptz NOT NULL DEFAULT now(),
    updated_at      timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT recipes_pk PRIMARY KEY (id),
    CONSTRAINT recipes_created_by_fk FOREIGN KEY (created_by) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT recipes_completed_by_fk FOREIGN KEY (completed_by) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT recipes_canonical_url_uk UNIQUE (canonical_url),
    CONSTRAINT recipes_import_status_ck CHECK (import_status IN ('PARSED', 'BOOKMARK_ONLY', 'USER_COMPLETED', 'MANUAL')),
    CONSTRAINT recipes_title_ck CHECK (char_length(title) BETWEEN 1 AND 300),
    CONSTRAINT recipes_description_ck CHECK (description IS NULL OR char_length(description) <= 2000),
    CONSTRAINT recipes_url_ck CHECK (canonical_url IS NULL OR (char_length(canonical_url) <= 2048 AND canonical_url ~ '^https://')),
    CONSTRAINT recipes_image_url_ck CHECK (image_url IS NULL OR (char_length(image_url) <= 2048 AND image_url ~ '^https?://')),
    CONSTRAINT recipes_minutes_ck CHECK (
        (prep_minutes  IS NULL OR prep_minutes  BETWEEN 0 AND 10080) AND
        (cook_minutes  IS NULL OR cook_minutes  BETWEEN 0 AND 10080) AND
        (total_minutes IS NULL OR total_minutes BETWEEN 0 AND 10080)),
    CONSTRAINT recipes_ingredients_ck CHECK (jsonb_typeof(ingredients) = 'array'),
    CONSTRAINT recipes_instructions_ck CHECK (jsonb_typeof(instructions) = 'array'),
    CONSTRAINT recipes_url_status_ck CHECK (
        (import_status IN ('PARSED', 'BOOKMARK_ONLY') AND canonical_url IS NOT NULL) OR
        (import_status IN ('USER_COMPLETED', 'MANUAL')))
);

CREATE INDEX recipes_cuisines_idx ON recipes USING gin (cuisines);
CREATE INDEX recipes_created_by_idx ON recipes (created_by);

CREATE TABLE user_recipes (
    id              uuid         NOT NULL DEFAULT gen_random_uuid(),
    user_id         uuid         NOT NULL,
    recipe_id       uuid         NOT NULL,
    status          text         NOT NULL DEFAULT 'TO_MAKE',
    source          text         NOT NULL,
    tier            text         NULL,
    rank_position   integer      NULL,
    score           numeric(3,1) NULL,
    times_made      integer      NOT NULL DEFAULT 0,
    saved_at        timestamptz  NOT NULL DEFAULT now(),
    first_made_at   timestamptz  NULL,
    last_made_at    timestamptz  NULL,
    updated_at      timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT user_recipes_pk PRIMARY KEY (id),
    CONSTRAINT user_recipes_user_fk FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT user_recipes_recipe_fk FOREIGN KEY (recipe_id) REFERENCES recipes (id) ON DELETE CASCADE,
    CONSTRAINT user_recipes_user_recipe_uk UNIQUE (user_id, recipe_id),
    CONSTRAINT user_recipes_rank_uk UNIQUE (user_id, tier, rank_position) DEFERRABLE INITIALLY DEFERRED,
    CONSTRAINT user_recipes_status_ck CHECK (status IN ('TO_MAKE', 'MADE')),
    CONSTRAINT user_recipes_source_ck CHECK (source IN ('EXTENSION', 'WEB')),
    CONSTRAINT user_recipes_tier_ck CHECK (tier IS NULL OR tier IN ('LOVED', 'FINE', 'DISLIKED')),
    CONSTRAINT user_recipes_score_ck CHECK (score IS NULL OR score BETWEEN 1.0 AND 10.0),
    CONSTRAINT user_recipes_made_ck CHECK (
        (status = 'TO_MAKE' AND tier IS NULL AND rank_position IS NULL AND score IS NULL AND times_made = 0) OR
        (status = 'MADE' AND tier IS NOT NULL AND rank_position IS NOT NULL AND rank_position >= 0
                         AND score IS NOT NULL AND times_made >= 1 AND first_made_at IS NOT NULL))
);

CREATE INDEX user_recipes_user_status_saved_idx ON user_recipes (user_id, status, saved_at DESC);
CREATE INDEX user_recipes_recipe_id_idx ON user_recipes (recipe_id);

CREATE TABLE posts (
    id              uuid        NOT NULL DEFAULT gen_random_uuid(),
    author_id       uuid        NOT NULL,
    type            text        NOT NULL,
    recipe_id       uuid        NOT NULL,
    cook_log_id     uuid        NULL,
    like_count      integer     NOT NULL DEFAULT 0,
    comment_count   integer     NOT NULL DEFAULT 0,
    created_at      timestamptz NOT NULL DEFAULT now(),
    deleted_at      timestamptz NULL,
    CONSTRAINT posts_pk PRIMARY KEY (id),
    CONSTRAINT posts_author_fk FOREIGN KEY (author_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT posts_recipe_fk FOREIGN KEY (recipe_id) REFERENCES recipes (id) ON DELETE CASCADE,
    CONSTRAINT posts_type_ck CHECK (type IN ('COOKED', 'SAVED')),
    CONSTRAINT posts_cook_log_ck CHECK ((type = 'COOKED') = (cook_log_id IS NOT NULL)),
    CONSTRAINT posts_counts_ck CHECK (like_count >= 0 AND comment_count >= 0)
);

-- Feed candidate query: posts by a set of authors, newest first
CREATE INDEX posts_author_created_idx ON posts (author_id, created_at DESC) WHERE deleted_at IS NULL;
-- Popular/discovery query and chronological fallback
CREATE INDEX posts_created_idx ON posts (created_at DESC) WHERE deleted_at IS NULL;
-- At most one live SAVED post per (author, recipe)
CREATE UNIQUE INDEX posts_saved_author_recipe_uk ON posts (author_id, recipe_id) WHERE type = 'SAVED' AND deleted_at IS NULL;
CREATE UNIQUE INDEX posts_cook_log_uk ON posts (cook_log_id) WHERE cook_log_id IS NOT NULL;
```

Notes:
- `ingredients`: JSON array of strings, e.g. `["2 eggs", "1 tbsp butter"]`. Max 100 items, each ≤ 500 chars (enforced in code).
- `instructions`: JSON array of `{"section": string|null, "text": string}`. Max 100 items, each `text` ≤ 2000 chars.
- `cuisines`, `categories`: lowercase, trimmed, deduplicated, max 5 each, each ≤ 40 chars.
- `raw_jsonld`: the selected Recipe node only, stored if ≤ 100 KB serialised; else `NULL`.
- `import_status` lifecycle: `BOOKMARK_ONLY` → `USER_COMPLETED` (first saver fills details) or → `PARSED` (a later import of the same URL found Recipe data). `PARSED` and `MANUAL` never change status.
- `user_recipes.rank_position` is 0-based within `(user_id, tier)`; 0 is the best. The unique constraint is `DEFERRABLE INITIALLY DEFERRED` so a single `UPDATE ... SET rank_position = rank_position + 1` can shift a range inside a transaction.
- `posts.cook_log_id` gets its foreign key in V5.

## V4__extension_tokens.sql

```sql
CREATE TABLE extension_tokens (
    id            uuid        NOT NULL DEFAULT gen_random_uuid(),
    user_id       uuid        NOT NULL,
    name          text        NOT NULL,
    token_hash    bytea       NOT NULL,
    token_prefix  text        NOT NULL,
    scopes        text[]      NOT NULL,
    created_at    timestamptz NOT NULL DEFAULT now(),
    last_used_at  timestamptz NULL,
    expires_at    timestamptz NOT NULL,
    revoked_at    timestamptz NULL,
    CONSTRAINT extension_tokens_pk PRIMARY KEY (id),
    CONSTRAINT extension_tokens_user_fk FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT extension_tokens_token_hash_uk UNIQUE (token_hash),
    CONSTRAINT extension_tokens_name_ck CHECK (char_length(name) BETWEEN 1 AND 60),
    CONSTRAINT extension_tokens_scopes_ck CHECK (scopes <@ ARRAY['recipes:save', 'library:read']::text[] AND cardinality(scopes) >= 1)
);

CREATE INDEX extension_tokens_user_id_idx ON extension_tokens (user_id);
```

`token_prefix` stores the first 8 characters after `ext_` so users can tell tokens apart in settings. The full token is shown to nobody after creation (it is handed to the extension only).

## V5__cooking_and_ranking.sql

```sql
CREATE TABLE cook_logs (
    id               uuid         NOT NULL DEFAULT gen_random_uuid(),
    user_id          uuid         NOT NULL,
    recipe_id        uuid         NOT NULL,
    user_recipe_id   uuid         NOT NULL,
    photo_media_id   uuid         NOT NULL,
    caption          text         NOT NULL DEFAULT '',
    is_recook        boolean      NOT NULL,
    recook_verdict   text         NULL,
    tier_at_cook     text         NOT NULL,
    score_at_cook    numeric(3,1) NOT NULL,
    created_at       timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT cook_logs_pk PRIMARY KEY (id),
    CONSTRAINT cook_logs_user_fk FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT cook_logs_recipe_fk FOREIGN KEY (recipe_id) REFERENCES recipes (id) ON DELETE CASCADE,
    CONSTRAINT cook_logs_user_recipe_fk FOREIGN KEY (user_recipe_id) REFERENCES user_recipes (id) ON DELETE CASCADE,
    CONSTRAINT cook_logs_photo_fk FOREIGN KEY (photo_media_id) REFERENCES media (id),
    CONSTRAINT cook_logs_photo_uk UNIQUE (photo_media_id),
    CONSTRAINT cook_logs_caption_ck CHECK (char_length(caption) <= 2000),
    CONSTRAINT cook_logs_verdict_ck CHECK (
        (is_recook = false AND recook_verdict IS NULL) OR
        (is_recook = true AND recook_verdict IN ('BETTER', 'SAME', 'WORSE'))),
    CONSTRAINT cook_logs_tier_ck CHECK (tier_at_cook IN ('LOVED', 'FINE', 'DISLIKED')),
    CONSTRAINT cook_logs_score_ck CHECK (score_at_cook BETWEEN 1.0 AND 10.0)
);

CREATE INDEX cook_logs_user_created_idx ON cook_logs (user_id, created_at DESC);
CREATE INDEX cook_logs_user_recipe_idx ON cook_logs (user_recipe_id, created_at DESC);

CREATE TABLE ranking_sessions (
    id                 uuid        NOT NULL DEFAULT gen_random_uuid(),
    user_id            uuid        NOT NULL,
    user_recipe_id     uuid        NOT NULL,
    status             text        NOT NULL DEFAULT 'ACTIVE',
    tier               text        NOT NULL,
    lo                 integer     NOT NULL,
    hi                 integer     NOT NULL,
    comparisons_done   integer     NOT NULL DEFAULT 0,
    max_comparisons    integer     NOT NULL DEFAULT 4,
    opponent_id        uuid        NULL,
    ranking_version    integer     NOT NULL,
    photo_media_id     uuid        NOT NULL,
    caption            text        NOT NULL DEFAULT '',
    cook_log_id        uuid        NULL,
    created_at         timestamptz NOT NULL DEFAULT now(),
    expires_at         timestamptz NOT NULL,
    completed_at       timestamptz NULL,
    CONSTRAINT ranking_sessions_pk PRIMARY KEY (id),
    CONSTRAINT ranking_sessions_user_fk FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ranking_sessions_user_recipe_fk FOREIGN KEY (user_recipe_id) REFERENCES user_recipes (id) ON DELETE CASCADE,
    CONSTRAINT ranking_sessions_opponent_fk FOREIGN KEY (opponent_id) REFERENCES user_recipes (id) ON DELETE SET NULL,
    CONSTRAINT ranking_sessions_photo_fk FOREIGN KEY (photo_media_id) REFERENCES media (id),
    CONSTRAINT ranking_sessions_cook_log_fk FOREIGN KEY (cook_log_id) REFERENCES cook_logs (id) ON DELETE SET NULL,
    CONSTRAINT ranking_sessions_status_ck CHECK (status IN ('ACTIVE', 'COMPLETED', 'ABANDONED', 'EXPIRED')),
    CONSTRAINT ranking_sessions_tier_ck CHECK (tier IN ('LOVED', 'FINE', 'DISLIKED')),
    CONSTRAINT ranking_sessions_bounds_ck CHECK (lo >= 0 AND lo <= hi),
    CONSTRAINT ranking_sessions_comparisons_ck CHECK (comparisons_done BETWEEN 0 AND max_comparisons),
    CONSTRAINT ranking_sessions_caption_ck CHECK (char_length(caption) <= 2000)
);

-- One active session per library entry
CREATE UNIQUE INDEX ranking_sessions_active_uk ON ranking_sessions (user_recipe_id) WHERE status = 'ACTIVE';
CREATE INDEX ranking_sessions_expires_idx ON ranking_sessions (expires_at) WHERE status = 'ACTIVE';

ALTER TABLE posts
    ADD CONSTRAINT posts_cook_log_fk FOREIGN KEY (cook_log_id) REFERENCES cook_logs (id) ON DELETE CASCADE;
```

## V6__follows.sql

```sql
CREATE TABLE follows (
    follower_id  uuid        NOT NULL,
    followee_id  uuid        NOT NULL,
    created_at   timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT follows_pk PRIMARY KEY (follower_id, followee_id),
    CONSTRAINT follows_follower_fk FOREIGN KEY (follower_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT follows_followee_fk FOREIGN KEY (followee_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT follows_not_self_ck CHECK (follower_id <> followee_id)
);

CREATE INDEX follows_followee_created_idx ON follows (followee_id, created_at DESC);
CREATE INDEX follows_follower_created_idx ON follows (follower_id, created_at DESC);
```

Follower/following counts are computed with `COUNT(*)` (≤ 1k rows per user; indexed).

## V7__engagement.sql

```sql
CREATE TABLE likes (
    post_id     uuid        NOT NULL,
    user_id     uuid        NOT NULL,
    created_at  timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT likes_pk PRIMARY KEY (post_id, user_id),
    CONSTRAINT likes_post_fk FOREIGN KEY (post_id) REFERENCES posts (id) ON DELETE CASCADE,
    CONSTRAINT likes_user_fk FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE INDEX likes_post_created_idx ON likes (post_id, created_at DESC);
-- Author-affinity feature: a viewer's recent likes
CREATE INDEX likes_user_created_idx ON likes (user_id, created_at DESC);

CREATE TABLE comments (
    id           uuid        NOT NULL DEFAULT gen_random_uuid(),
    post_id      uuid        NOT NULL,
    author_id    uuid        NOT NULL,
    parent_id    uuid        NULL,
    body         text        NOT NULL,
    reply_count  integer     NOT NULL DEFAULT 0,
    created_at   timestamptz NOT NULL DEFAULT now(),
    deleted_at   timestamptz NULL,
    CONSTRAINT comments_pk PRIMARY KEY (id),
    CONSTRAINT comments_post_fk FOREIGN KEY (post_id) REFERENCES posts (id) ON DELETE CASCADE,
    CONSTRAINT comments_author_fk FOREIGN KEY (author_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT comments_parent_fk FOREIGN KEY (parent_id) REFERENCES comments (id) ON DELETE CASCADE,
    CONSTRAINT comments_body_ck CHECK (char_length(body) BETWEEN 1 AND 1000),
    CONSTRAINT comments_reply_count_ck CHECK (reply_count >= 0)
);

-- Top-level comments of a post, oldest first
CREATE INDEX comments_post_top_created_idx ON comments (post_id, created_at) WHERE parent_id IS NULL;
-- Replies of a comment, oldest first
CREATE INDEX comments_parent_created_idx ON comments (parent_id, created_at) WHERE parent_id IS NOT NULL;
-- Author-affinity feature: a viewer's recent comments
CREATE INDEX comments_author_created_idx ON comments (author_id, created_at DESC);
```

Depth rule (enforced in code): a comment's `parent_id` must reference a comment whose own `parent_id IS NULL` and which belongs to the same post. Deleting a comment sets `deleted_at` and replaces the body with nothing in API output (`"body": null, "deleted": true`); replies remain visible. `posts.comment_count` counts non-deleted comments including replies.

## V8__messaging.sql

```sql
CREATE TABLE conversations (
    id               uuid        NOT NULL DEFAULT gen_random_uuid(),
    user_low_id      uuid        NOT NULL,
    user_high_id     uuid        NOT NULL,
    last_message_id  bigint      NULL,
    last_message_at  timestamptz NULL,
    created_at       timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT conversations_pk PRIMARY KEY (id),
    CONSTRAINT conversations_low_fk FOREIGN KEY (user_low_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT conversations_high_fk FOREIGN KEY (user_high_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT conversations_pair_uk UNIQUE (user_low_id, user_high_id),
    CONSTRAINT conversations_order_ck CHECK (user_low_id < user_high_id)
);

CREATE TABLE conversation_participants (
    conversation_id        uuid        NOT NULL,
    user_id                uuid        NOT NULL,
    last_read_message_id   bigint      NULL,
    last_read_at           timestamptz NULL,
    joined_at              timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT conversation_participants_pk PRIMARY KEY (conversation_id, user_id),
    CONSTRAINT conversation_participants_conversation_fk FOREIGN KEY (conversation_id) REFERENCES conversations (id) ON DELETE CASCADE,
    CONSTRAINT conversation_participants_user_fk FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE INDEX conversation_participants_user_idx ON conversation_participants (user_id);

CREATE TABLE messages (
    id                 bigint      GENERATED ALWAYS AS IDENTITY,
    conversation_id    uuid        NOT NULL,
    sender_id          uuid        NOT NULL,
    client_message_id  uuid        NOT NULL,
    kind               text        NOT NULL,
    body               text        NULL,
    recipe_id          uuid        NULL,
    created_at         timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT messages_pk PRIMARY KEY (id),
    CONSTRAINT messages_conversation_fk FOREIGN KEY (conversation_id) REFERENCES conversations (id) ON DELETE CASCADE,
    CONSTRAINT messages_sender_fk FOREIGN KEY (sender_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT messages_recipe_fk FOREIGN KEY (recipe_id) REFERENCES recipes (id) ON DELETE SET NULL,
    CONSTRAINT messages_idempotency_uk UNIQUE (sender_id, client_message_id),
    CONSTRAINT messages_kind_ck CHECK (kind IN ('TEXT', 'RECIPE_CARD')),
    CONSTRAINT messages_body_ck CHECK (body IS NULL OR char_length(body) BETWEEN 1 AND 4000),
    CONSTRAINT messages_kind_payload_ck CHECK (
        (kind = 'TEXT' AND body IS NOT NULL AND recipe_id IS NULL) OR
        (kind = 'RECIPE_CARD'))
);

-- History pagination: newest first within a conversation
CREATE INDEX messages_conversation_id_idx ON messages (conversation_id, id DESC);

ALTER TABLE conversations
    ADD CONSTRAINT conversations_last_message_fk FOREIGN KEY (last_message_id) REFERENCES messages (id) ON DELETE SET NULL;

-- Inbox ordering
CREATE INDEX conversations_last_message_at_idx ON conversations (last_message_at DESC NULLS LAST);
```

Notes:
- A `RECIPE_CARD` whose recipe was deleted keeps the row with `recipe_id = NULL`; the API renders it as "Recipe unavailable". On insert, `RECIPE_CARD` requires a non-null `recipe_id` (checked in code; the DB allows NULL only so `ON DELETE SET NULL` works).
- Unread count for a user = number of conversations where `last_message_id > COALESCE(my last_read_message_id, 0)` and the last message's sender is not me.

## Version 2 readiness (not built)

v2 will add, in a new migration:
```sql
CREATE EXTENSION IF NOT EXISTS vector;
ALTER TABLE recipes ADD COLUMN embedding vector(384);
CREATE INDEX recipes_embedding_idx ON recipes USING hnsw (embedding vector_cosine_ops);
```
Nothing in v1 may depend on this. The Postgres image already ships the extension.
