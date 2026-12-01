# 03 — API contract

This file is the contract between the API, the web app, and the extension. **Any change to an endpoint, field, status code, or WebSocket message must be made here first**, in the same commit as the code change.

## Conventions

- Base URL: `{API}` = `http://localhost:8080` locally. All REST paths start with `/api`.
- JSON only (`Content-Type: application/json`), UTF-8. Field names `camelCase`.
- Timestamps: ISO-8601 UTC with milliseconds and `Z`, e.g. `"2026-12-01T22:17:03.120Z"`.
- IDs: strings. UUIDs everywhere except message IDs, which are decimal strings of a 64-bit integer (`"10452"`).
- Scores: JSON numbers with one decimal (`8.7`).
- Absent optional values are `null`, never omitted.
- **Auth column** in tables: `—` public (no token), `JWT` web access token, `JWT|EXT(scope)` either a JWT or an extension token with that scope. Endpoints not marked `EXT` reject extension tokens with `403 INSUFFICIENT_SCOPE`.
- **Pagination:** cursor-based. Request `?cursor=<opaque>&limit=<n>` (default 20, max 50). Response:
  ```json
  { "items": [ ... ], "nextCursor": "eyJ0IjoiMjAyNi0xMi0wMVQyMjoxNzowMy4xMjBaIiwiaWQiOiIuLi4ifQ" }
  ```
  `nextCursor` is `null` on the last page. Cursors are base64url-encoded JSON and opaque to clients. An invalid cursor returns `400 VALIDATION_FAILED`.
- Every response includes `X-Request-Id` (echoes the request header if it's a valid UUID, else a new UUID).

## Error format

All errors use RFC 9457 Problem Details with extra fields:

```json
{
  "type": "about:blank",
  "title": "Validation failed",
  "status": 400,
  "code": "VALIDATION_FAILED",
  "detail": "One or more fields are invalid.",
  "errors": [ { "field": "username", "message": "must match ^[a-z0-9_]{3,20}$" } ],
  "requestId": "5f0c3c1e-8a63-4b8e-9f7e-0b8e5d1d2a41"
}
```

`errors` is present only for `VALIDATION_FAILED` (otherwise `[]`).

| Code | HTTP | Meaning |
|---|---|---|
| `VALIDATION_FAILED` | 400 | Bean validation or business-rule validation failed. |
| `MALFORMED_REQUEST` | 400 | Unparseable JSON, wrong types, bad cursor. |
| `CANNOT_FOLLOW_SELF` | 400 | |
| `COMMENT_DEPTH_EXCEEDED` | 400 | Reply to a reply. |
| `UNAUTHENTICATED` | 401 | Missing or invalid token. |
| `TOKEN_EXPIRED` | 401 | Access JWT expired; client should refresh. |
| `INVALID_CREDENTIALS` | 401 | Login failed. Same response for unknown user and wrong password. |
| `REFRESH_TOKEN_INVALID` | 401 | Missing, expired, revoked, or reused refresh token. |
| `FORBIDDEN` | 403 | Authenticated but not allowed. |
| `INSUFFICIENT_SCOPE` | 403 | Extension token used on a non-extension endpoint or missing scope. |
| `RECIPE_NOT_EDITABLE` | 403 | |
| `MUTUAL_FOLLOW_REQUIRED` | 403 | DM rules. |
| `NOT_FOUND` | 404 | Resource doesn't exist **or** caller may not know it exists. |
| `EMAIL_TAKEN` | 409 | |
| `USERNAME_TAKEN` | 409 | |
| `RANKING_CHANGED` | 409 | Ranked list changed during a ranking session; restart. |
| `SESSION_NOT_ACTIVE` | 409 | Ranking session completed, abandoned, or expired. |
| `MEDIA_NOT_READY` | 409 | Referenced media isn't `READY`. |
| `MEDIA_IN_USE` | 409 | Cook photo already attached to a cook log. |
| `ALREADY_ACTIVE_SESSION` | 409 | A ranking session is already active for this entry. Body includes `"sessionId"`. |
| `PAYLOAD_TOO_LARGE` | 413 | Request body over limit (see `08-security.md`). |
| `UPLOAD_MISMATCH` | 422 | Uploaded object size/type differs from declaration. |
| `UNSUPPORTED_IMAGE` | 422 | Can't decode the image. |
| `RATE_LIMITED` | 429 | Includes `Retry-After` header (seconds). |
| `INTERNAL_ERROR` | 500 | Never includes stack traces. |

## Shared objects

```jsonc
// UserSummary
{ "id": "7c0e…", "username": "alex", "displayName": "Alex Kim", "avatarUrl": "https://media.recipi.app/media/9a1…/thumb.jpg" }

// Media
{ "id": "9a1…", "status": "READY", "url": "https://…/media/9a1…/full.jpg", "thumbUrl": "https://…/media/9a1…/thumb.jpg", "width": 1600, "height": 1200 }
// url/thumbUrl/width/height are null unless status = READY

// RecipeSummary
{
  "id": "3d2…", "title": "Shakshuka", "imageUrl": "https://cdn.example.com/shak.jpg",
  "sourceDomain": "example.com", "canonicalUrl": "https://example.com/shakshuka",
  "importStatus": "PARSED", "totalMinutes": 35, "cuisines": ["middle eastern"]
}

// RecipeDetail = RecipeSummary + …
{
  "description": "Eggs poached in spiced tomato sauce.", "authorName": "Jane Doe",
  "categories": ["breakfast"], "yieldText": "4 servings",
  "prepMinutes": 10, "cookMinutes": 25,
  "ingredients": ["6 eggs", "1 can crushed tomatoes"],
  "instructions": [ { "section": null, "text": "Heat oil in a skillet." } ],
  "createdBy": { /* UserSummary */ },
  "canEdit": false,
  "savedByCount": 12,
  "viewerEntry": { /* LibraryEntry without recipe, or null */ }
}

// LibraryEntry
{
  "id": "e41…", "status": "MADE", "source": "EXTENSION",
  "tier": "LOVED", "score": 8.7, "rankPosition": 2, "timesMade": 1,
  "savedAt": "2026-11-20T18:02:11.000Z", "lastMadeAt": "2026-11-28T00:14:52.000Z",
  "recipe": { /* RecipeSummary */ }
}
// TO_MAKE entries: tier, score, rankPosition, lastMadeAt are null; timesMade 0

// Post
{
  "id": "p88…", "type": "COOKED",
  "author": { /* UserSummary */ },
  "recipe": { /* RecipeSummary */ },
  "cook": {
    "photo": { /* Media */ }, "caption": "Added feta.", "tier": "LOVED", "score": 8.7,
    "isRecook": false, "recookVerdict": null
  },
  "likeCount": 4, "commentCount": 2, "viewerHasLiked": true,
  "createdAt": "2026-11-28T00:14:52.000Z",
  "canDelete": false
}
// SAVED posts: "cook": null

// Comment
{
  "id": "c19…", "postId": "p88…", "parentId": null,
  "author": { /* UserSummary */ }, "body": "Looks great!", "deleted": false,
  "replyCount": 1, "createdAt": "2026-11-28T01:00:00.000Z", "canDelete": true
}
// deleted comments: body null, deleted true

// RecipeCard (inside messages)
{ "id": "3d2…", "title": "Shakshuka", "imageUrl": "https://…", "sourceDomain": "example.com", "senderScore": 8.7 }
// senderScore = the sender's current score for that recipe, or null. Whole card is null if the recipe was deleted.

// Message
{
  "id": "10452", "conversationId": "cv1…", "senderId": "7c0e…",
  "clientMessageId": "0b6f…", "kind": "TEXT", "body": "Made your ramen!",
  "recipe": null, "createdAt": "2026-12-01T22:17:03.120Z"
}

// Conversation
{
  "id": "cv1…", "otherUser": { /* UserSummary */ },
  "lastMessage": { /* Message or null */ },
  "otherLastReadMessageId": "10450",
  "unread": true, "canSend": true
}
```

---

## Health

| Method | Path | Auth | Response |
|---|---|---|---|
| GET | `/api/health` | — | `200 {"status":"UP","version":"0.1.0","commit":"a1b2c3d"}` |

`version` and `commit` come from build info. Actuator endpoints (`/actuator/health`, `/actuator/prometheus`) run on management port `8081` and are not exposed publicly.

## Auth

### POST `/api/auth/signup` — `—`
Request:
```json
{ "email": "alex@example.com", "username": "alex", "displayName": "Alex Kim", "password": "correct horse battery" }
```
Rules: email valid format ≤ 254; username lowercased then `^[a-z0-9_]{3,20}$`, not reserved; displayName 1–50 after trim; password 10–128 chars.
Response `201`:
```json
{ "accessToken": "eyJhbGciOi…", "expiresIn": 900, "user": { "id": "7c0e…", "email": "alex@example.com", "username": "alex", "displayName": "Alex Kim", "bio": "", "avatar": null, "createdAt": "…" } }
```
Plus `Set-Cookie: recipi_rt=<token>; Path=/api/auth; HttpOnly; SameSite=Lax; Max-Age=2592000; Secure` (Secure omitted when `COOKIE_SECURE=false`).
Errors: `400 VALIDATION_FAILED`, `409 EMAIL_TAKEN`, `409 USERNAME_TAKEN`, `429 RATE_LIMITED`.

### POST `/api/auth/login` — `—`
Request: `{ "login": "alex", "password": "correct horse battery" }` (`login` is email or username).
Response `200`: same body and cookie as signup. Errors: `401 INVALID_CREDENTIALS`, `429`.

### POST `/api/auth/refresh` — refresh cookie
No body. Requires header `X-Requested-With: recipi-web` and `Origin` equal to `WEB_ORIGIN` (CSRF defence, see `08-security.md`). Rotates the refresh token (new cookie) and returns `200` with the same body as login.
Errors: `401 REFRESH_TOKEN_INVALID` (and clears the cookie with `Max-Age=0`), `403 FORBIDDEN` (missing header or wrong origin), `429`.

### POST `/api/auth/logout` — refresh cookie
Same header/origin requirement as refresh (`403 FORBIDDEN` otherwise). Revokes the presented refresh token's family, clears the cookie, and closes the user's WebSocket sessions. `204` even if no valid cookie was sent.

## Current user

### GET `/api/me` — `JWT`
`200` → `{ "id", "email", "username", "displayName", "bio", "avatar": Media|null, "createdAt" }`

### PATCH `/api/me` — `JWT`
Request (all optional): `{ "displayName": "Alex K.", "bio": "Weeknight cook.", "avatarMediaId": "9a1…" }`. `avatarMediaId: null` removes the avatar.
Rules: avatar media must be owned by caller, purpose `AVATAR`, status `READY`.
`200` → same as GET `/api/me`. Errors: `400`, `409 MEDIA_NOT_READY`, `404` (media not found or not owned).

## Users and follows

### GET `/api/users/search?q=al&limit=10` — `JWT`
Prefix match on username (lowercased, `^[a-z0-9_]{1,20}$`). Ordered by username. Max 20.
`200` → `{ "items": [ UserSummary + "viewerIsFollowing": bool ] }`

### GET `/api/users/{username}` — `JWT`
`200`:
```json
{
  "user": { "id": "…", "username": "sam", "displayName": "Sam Lee", "bio": "…", "avatarUrl": "…", "createdAt": "…" },
  "counts": { "followers": 120, "following": 85, "made": 42, "toMake": 31 },
  "viewer": { "isSelf": false, "isFollowing": true, "followsYou": true, "canMessage": true }
}
```
`canMessage` = mutual follow. Errors: `404`.

### GET `/api/users/{username}/rankings?tier=LOVED` — `JWT`
The user's MADE entries. Without `tier`, returns all three tiers. Not paginated (max a few hundred).
`200` → `{ "tiers": { "LOVED": [LibraryEntry…], "FINE": [ … ], "DISLIKED": [ … ] } }` ordered by `rankPosition` ascending. With `tier`, only that key is present.

### GET `/api/users/{username}/to-make?cursor=` — `JWT`
TO_MAKE entries, newest saved first. Paginated `LibraryEntry`.

### GET `/api/users/{username}/posts?cursor=` — `JWT`
The user's non-deleted posts, newest first. Paginated `Post`.

### GET `/api/users/{username}/followers?cursor=` and `/following?cursor=` — `JWT`
Paginated `UserSummary + "viewerIsFollowing"`, newest follow first.

### PUT `/api/users/{username}/follow` — `JWT`
Idempotent. `204`. Errors: `400 CANNOT_FOLLOW_SELF`, `404`, `429`.

### DELETE `/api/users/{username}/follow` — `JWT`
Idempotent. `204`. Errors: `404`.

## Media

### POST `/api/media/uploads` — `JWT`
Request: `{ "purpose": "COOK_PHOTO", "contentType": "image/jpeg", "byteSize": 2483011 }`
Rules: purpose `AVATAR|COOK_PHOTO`; contentType `image/jpeg|image/png|image/webp`; byteSize 1–10,485,760.
`201`:
```json
{
  "media": { "id": "9a1…", "status": "PENDING", "url": null, "thumbUrl": null, "width": null, "height": null },
  "upload": {
    "method": "PUT",
    "url": "https://<account>.r2.cloudflarestorage.com/recipi-media/uploads/9a1…?X-Amz-…",
    "headers": { "Content-Type": "image/jpeg", "Content-Length": "2483011" },
    "expiresAt": "2026-12-01T22:22:03.000Z"
  }
}
```
Presigned URL valid 5 minutes, signs `Content-Type` and `Content-Length`. Errors: `400`, `429`.

### POST `/api/media/{id}/complete` — `JWT`
Owner only. Processes the upload (see D13). `200` → `Media` with `status: "READY"`. Idempotent if already READY.
Errors: `404` (not found / not owner / object missing), `422 UPLOAD_MISMATCH`, `422 UNSUPPORTED_IMAGE`.

## Recipes and saving

### POST `/api/saves/import` — `JWT|EXT(recipes:save)`
Called by the extension (and by tests). Creates or reuses the canonical recipe and saves it for the caller.
Request (max body 600 KB):
```json
{
  "pageUrl": "https://www.example.com/recipes/shakshuka?utm_source=pin#comments",
  "canonicalUrl": "https://www.example.com/recipes/shakshuka",
  "documentTitle": "Shakshuka Recipe | Example Kitchen",
  "ogTitle": "Shakshuka",
  "ogImage": "https://cdn.example.com/shak.jpg",
  "jsonLd": [ "{\"@context\":\"https://schema.org\",\"@type\":\"Recipe\",\"name\":\"Shakshuka\", … }" ],
  "source": "EXTENSION"
}
```
Rules: `pageUrl` required, http(s), ≤ 2048. `jsonLd` ≤ 20 strings, each ≤ 200 KB. `source` `EXTENSION|WEB`.
Response `201` (new save) or `200` (already saved):
```json
{ "alreadySaved": false, "entry": { /* LibraryEntry */ }, "recipe": { /* RecipeSummary */ } }
```
Side effects on a new save: `user_recipes` row (TO_MAKE), `SAVED` post. Errors: `400`, `401`, `403 INSUFFICIENT_SCOPE`, `413`, `429`.

### POST `/api/recipes` — `JWT`
Manual entry; also saves it for the caller (source `WEB`).
Request:
```json
{
  "title": "Grandma's Dumplings", "description": null, "sourceUrl": null, "imageUrl": null,
  "cuisines": ["chinese"], "categories": ["dinner"], "yieldText": "40 dumplings",
  "prepMinutes": 60, "cookMinutes": 15, "totalMinutes": 75,
  "ingredients": ["500 g flour", "300 g pork"],
  "instructions": [ { "section": "Dough", "text": "Mix flour and water." } ]
}
```
If `sourceUrl` is given and its normalised form already exists as a recipe, the existing recipe is saved instead and returned with `200`. Otherwise `201`. `import_status = MANUAL`, `canonical_url = NULL` (sourceUrl without existing match is stored in `canonical_url` only if it's https; otherwise ignored).
Response: `{ "alreadySaved": bool, "entry": LibraryEntry, "recipe": RecipeDetail }`.

### GET `/api/recipes/{id}` — `JWT`
`200` → `RecipeDetail`. Errors: `404`.

### PATCH `/api/recipes/{id}` — `JWT`
Same fields as POST `/api/recipes` except `sourceUrl`; all optional. Editability rules in `08-security.md`. Completing a `BOOKMARK_ONLY` recipe (first editor) sets `import_status = USER_COMPLETED` and `completed_by = caller`.
`200` → `RecipeDetail`. Errors: `400`, `403 RECIPE_NOT_EDITABLE`, `404`.

### GET `/api/recipes/{id}/savers?cursor=` — `JWT`
People who saved or made it, newest first: paginated `{ "user": UserSummary, "status": "MADE", "score": 8.7 }` (score null if TO_MAKE).

## Library (own)

### GET `/api/library?status=TO_MAKE&cursor=` — `JWT|EXT(library:read)`
Caller's entries. `TO_MAKE` newest saved first (paginated). `MADE` returns the same shape as `/rankings` (all tiers, not paginated).

### GET `/api/library/lookup?url=<encoded pageUrl>` — `JWT|EXT(library:read)`
Normalises the URL and checks the caller's library.
`200` → `{ "saved": true, "entry": LibraryEntry }` or `{ "saved": false, "entry": null }`.

### DELETE `/api/library/{entryId}` — `JWT`
Owner only. Removes the entry. If MADE: remove from ranking (shift positions below up by 1, recompute tier scores, bump `ranking_version`). Soft-deletes the caller's live `SAVED` post for that recipe. Cook logs and COOKED posts remain (their recipe card still links). `204`. Errors: `404`.

## Cooking and ranking

### POST `/api/library/{entryId}/cooks` — `JWT`
Owner only. Two request shapes depending on the entry's current status.

**First cook** (entry status `TO_MAKE`):
```json
{ "photoMediaId": "9a1…", "caption": "Added feta.", "tier": "LOVED" }
```
Creates a ranking session (see `04-algorithms.md`). Response `201`:
```json
{
  "session": { "id": "rs1…", "status": "ACTIVE", "tier": "LOVED", "comparisonsDone": 0, "maxComparisons": 3, "expiresAt": "…" },
  "comparison": { "opponent": { /* LibraryEntry */ } },
  "result": null
}
```
If the tier is empty, the session completes immediately: `"comparison": null`, `"result"` filled (below), session status `COMPLETED`.

**Re-cook** (entry status `MADE`):
```json
{ "photoMediaId": "9b2…", "caption": "Even better with extra cumin.", "verdict": "BETTER" }
```
`verdict`: `BETTER|SAME|WORSE`. Applied immediately. Response `201` with `"session": null, "comparison": null, "result": {…}`.

**Result object:**
```json
{
  "entry": { /* LibraryEntry, now MADE */ },
  "post": { /* Post (COOKED) */ },
  "previousScore": null
}
```

Rules: photo media owned by caller, purpose `COOK_PHOTO`, status `READY`, not used by another cook log or active session. Caption ≤ 2000.
Errors: `400` (wrong shape for status), `404`, `409 MEDIA_NOT_READY`, `409 MEDIA_IN_USE`, `409 ALREADY_ACTIVE_SESSION`.

### GET `/api/ranking-sessions/{id}` — `JWT`
Owner only. Returns `{ session, comparison, result }` for resuming after a page reload. Expired sessions return status `EXPIRED`.

### POST `/api/ranking-sessions/{id}/answers` — `JWT`
Request: `{ "opponentId": "e33…", "answer": "NEW" }` — `answer` is `NEW` (prefer the dish being ranked), `EXISTING` (prefer the opponent), or `SKIP` (too close to call). `opponentId` must equal the session's current opponent (guards against double-submits).
Response `200`: `{ session, comparison, result }` — either the next comparison, or `comparison: null` and `result` filled.
Errors: `400` (opponent mismatch), `404`, `409 SESSION_NOT_ACTIVE`, `409 RANKING_CHANGED` (session is marked `ABANDONED`; client should restart via POST cooks with the same photo).

### DELETE `/api/ranking-sessions/{id}` — `JWT`
Owner only. Marks `ABANDONED`. The photo can be reused. `204`.

## Feed and posts

### GET `/api/feed?cursor=&limit=20` — `JWT`
Ranked home feed (`04-algorithms.md`). Paginated `Post`. Extra top-level field when `recipi.feed.debug-enabled=true`: each item gets `"debug": { "score": 0.71, "recency": 0.93, "engagement": 0.21, "affinity": 0.66, "source": "FOLLOWING" }`. Never enabled in production.

### GET `/api/posts/{id}` — `JWT`
`200` → `Post`. Deleted posts → `404`.

### DELETE `/api/posts/{id}` — `JWT`
Author only. Soft delete. For COOKED posts the cook log remains (ranking unaffected). `204`. Errors: `404` (also for non-authors — don't reveal), `403` never used here.

### PUT `/api/posts/{id}/like` — `JWT`
Idempotent. `200` → `{ "liked": true, "likeCount": 5 }`. Errors: `404`, `429`.

### DELETE `/api/posts/{id}/like` — `JWT`
Idempotent. `200` → `{ "liked": false, "likeCount": 4 }`.

### GET `/api/posts/{id}/likes?cursor=` — `JWT`
Paginated `UserSummary`, newest like first.

### GET `/api/posts/{id}/comments?cursor=` — `JWT`
Top-level comments oldest first, each with up to 3 earliest replies:
```json
{ "items": [ { /* Comment */ "replies": [ /* Comment */ ] } ], "nextCursor": null }
```

### GET `/api/comments/{id}/replies?cursor=` — `JWT`
All replies to a top-level comment, oldest first. Paginated `Comment`.

### POST `/api/posts/{id}/comments` — `JWT`
Request: `{ "body": "Looks great!", "parentId": null }`. Body trimmed, 1–1000 chars.
`201` → `Comment`. Errors: `400 COMMENT_DEPTH_EXCEEDED`, `400`, `404` (post or parent), `429`.

### DELETE `/api/comments/{id}` — `JWT`
Comment author **or** post author. Soft delete. `204`. Errors: `404`.

## Extension tokens

### POST `/api/extension-tokens` — `JWT`
Request: `{ "name": "Chrome on MacBook" }`. Scopes are always `["recipes:save","library:read"]`. Expiry 180 days. Max 5 active tokens per user (oldest is revoked when creating a 6th).
`201` → `{ "id": "…", "name": "…", "token": "ext_3q2…", "tokenPrefix": "3q2Zk1aB", "scopes": [...], "expiresAt": "…" }`. The `token` is returned only here.

### GET `/api/extension-tokens` — `JWT`
`200` → `{ "items": [ { "id", "name", "tokenPrefix", "scopes", "createdAt", "lastUsedAt", "expiresAt" } ] }` (active only).

### DELETE `/api/extension-tokens/{id}` — `JWT`
Revoke. `204`. Errors: `404`.

### GET `/api/extension/whoami` — `EXT(library:read)`
Lets the extension verify its token. `200` → `{ "user": UserSummary, "tokenExpiresAt": "…" }`. Errors: `401`.

## Conversations (REST)

### GET `/api/conversations?cursor=` — `JWT`
Caller's conversations with at least one message, ordered by `last_message_at` desc. Paginated `Conversation`.

### POST `/api/conversations` — `JWT`
Request: `{ "username": "sam" }`. Get-or-create the 1:1 conversation. Requires mutual follow to **create**; an existing conversation is returned regardless.
`200` (existing) or `201` (created) → `Conversation`. Errors: `400` (self), `403 MUTUAL_FOLLOW_REQUIRED`, `404`.

### GET `/api/conversations/{id}` — `JWT`
Participant only. `200` → `Conversation`. Errors: `404`.

### GET `/api/conversations/{id}/messages?before=<messageId>&limit=30` — `JWT`
Participant only. Messages with `id < before` (or newest if omitted), returned newest first. Max 100.
`200` → `{ "items": [Message…], "hasMore": true }`.

### GET `/api/conversations/unread-count` — `JWT`
`200` → `{ "count": 2 }` (number of conversations with unread messages).

---

## WebSocket (STOMP)

- Endpoint: `{API}/ws` → `ws://localhost:8080/ws` (raw WebSocket; STOMP subprotocol `v12.stomp`).
- Allowed origins: `WEB_ORIGIN` only.
- Heartbeat: server and client `10000,10000`.
- **CONNECT** frame must include header `Authorization: Bearer <access JWT>`. Invalid/expired → server sends `ERROR` frame with `message:UNAUTHENTICATED` and closes. Extension tokens are rejected.
- Auth is checked at CONNECT only; the session lives until disconnect or 24 h, whichever comes first. Every SEND is authorised against current DB state (participant, mutual follow). On logout the server closes that user's sessions (event via `chat:events`).
- Max inbound frame 64 KB. Max 5 concurrent sessions per user (6th CONNECT gets `ERROR message:TOO_MANY_SESSIONS`).
- Client libraries: `@stomp/stompjs` in the web app; it reconnects with exponential backoff (1 s → 30 s, jitter) and refreshes the JWT before reconnecting.

### Client → server (SEND)

**`/app/chat.send`**
```json
{ "conversationId": "cv1…", "clientMessageId": "0b6f2c7e-…", "kind": "TEXT", "body": "Made your ramen!", "recipeId": null }
```
```json
{ "conversationId": "cv1…", "clientMessageId": "5e8a…", "kind": "RECIPE_CARD", "body": "Try this", "recipeId": "3d2…" }
```
Rules: participant; mutual follow at send time; TEXT body 1–4000 after trim; RECIPE_CARD needs an existing `recipeId`, optional body ≤ 4000. Idempotent on `(sender, clientMessageId)`: a duplicate returns the original ack and is not re-broadcast. Rate limit 30 messages / 10 s per user.

**`/app/chat.typing`**
```json
{ "conversationId": "cv1…", "typing": true }
```
Client sends `typing:true` at most once per 3 s while the user is typing, and `typing:false` when input is cleared, sent, or idle 5 s. Server drops (doesn't error) frames over 1/s per user per conversation. Not persisted.

**`/app/chat.read`**
```json
{ "conversationId": "cv1…", "lastReadMessageId": "10452" }
```
Sets `last_read_message_id = max(current, given)`, only if the message belongs to the conversation. Sent when the conversation is visible and new messages arrive or on open.

### Server → client (SUBSCRIBE)

Clients subscribe to all five on connect.

**`/user/queue/messages`** — new message in any of the user's conversations (also echoed to the sender's other sessions):
```json
{ "type": "MESSAGE", "message": { /* Message */ } }
```

**`/user/queue/acks`** — result of the user's own `chat.send`:
```json
{ "clientMessageId": "0b6f…", "status": "OK", "message": { /* Message */ }, "error": null }
```
```json
{ "clientMessageId": "0b6f…", "status": "ERROR", "message": null, "error": { "code": "MUTUAL_FOLLOW_REQUIRED", "detail": "You can only message people who follow you back." } }
```

**`/user/queue/typing`**
```json
{ "type": "TYPING", "conversationId": "cv1…", "userId": "7c0e…", "typing": true }
```
Clients hide the indicator after 6 s without a refresh, or on `typing:false`, or on a message from that user.

**`/user/queue/reads`** — the other participant read up to a message:
```json
{ "type": "READ", "conversationId": "cv1…", "userId": "7c0e…", "lastReadMessageId": "10452", "readAt": "…" }
```

**`/user/queue/errors`** — errors not tied to a `chat.send` (bad JSON, unknown destination, rate limit on typing/read):
```json
{ "code": "MALFORMED_REQUEST", "detail": "…" }
```

### Redis pub/sub envelope (internal, channel `chat:events`)

```json
{ "eventId": "uuid", "originInstance": "api-1", "type": "MESSAGE|TYPING|READ|DISCONNECT_USER", "recipientUserIds": ["…"], "payload": { /* exact client payload */ }, "sentAt": "…" }
```
`payload` is delivered to `/user/queue/messages|typing|reads` according to `type`. `DISCONNECT_USER` closes all local sessions of the listed users.
