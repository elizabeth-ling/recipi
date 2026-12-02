# 08 — Security

## Threat model (what we defend against)

- Account takeover via credential stuffing or token theft.
- XSS stealing tokens or acting as the user.
- CSRF on cookie-authenticated endpoints.
- Users reading or changing other users' data (IDOR).
- Malicious recipe pages injecting script through imported data or tricking the extension.
- Abusive volume (spam comments, message floods, upload abuse).
- Privacy leaks through photo metadata.

Out of scope: DDoS, compromised infrastructure, malicious browser extensions installed by the user.

## Authentication

### Passwords
- BCrypt (Spring `BCryptPasswordEncoder`, strength 12) over `base64(SHA-256(utf8(password)))`, so passwords longer than BCrypt's 72-byte input limit work (ADR 0003 A15).
- Policy: 10–128 characters, not equal to username or email, not in a bundled list of the 10,000 most common passwords (`backend/src/main/resources/security/common-passwords.txt`). No composition rules.
- Login compares against a dummy hash when the user doesn't exist (equal timing).

### Access token (JWT)
- HS256, secret from `JWT_SECRET` (≥ 64 bytes; app refuses to start otherwise).
- Claims: `sub` (user id), `iat`, `exp` (+15 min), `jti`, `typ: "access"`, `iss: "recipi"`.
- Library: `io.jsonwebtoken:jjwt` (or Nimbus via `spring-security-oauth2-jose`); validate signature, `exp` (30 s leeway), `iss`, `typ`.
- Stored only in web app memory. Never in `localStorage`, cookies, or URLs.

### Refresh token
- 32 random bytes from `SecureRandom`, base64url (43 chars). DB stores `SHA-256(token)`.
- Cookie `recipi_rt`: `HttpOnly; SameSite=Lax; Path=/api/auth; Max-Age=2592000; Secure` (prod).
- **Rotation:** every `/api/auth/refresh` revokes the presented token (`revoked_at`, `replaced_by`) and issues a new one in the same `family_id`.
- **Reuse detection:** presenting a token that is already revoked revokes **every** token in its family and returns `401 REFRESH_TOKEN_INVALID`. Log a WARN with user id.
- Logout revokes the family.
- Cleanup job (daily, `@Scheduled`) deletes refresh tokens expired > 7 days.

### Extension token
- Format `ext_` + 43 base64url chars (32 random bytes). DB stores SHA-256 hash; lookup by hash.
- Scopes `recipes:save`, `library:read`. Expiry 180 days. `last_used_at` updated at most once per hour per token (avoid write per request).
- Accepted **only** on: `POST /api/saves/import`, `GET /api/library`, `GET /api/library/lookup`, `GET /api/extension/whoami`. Every other endpoint rejects it with `403 INSUFFICIENT_SCOPE`. Implemented as a separate authentication filter that sets an `ExtensionTokenAuthentication` with `SCOPE_*` authorities; endpoints declare required authorities in `SecurityConfig`.
- Stored in `chrome.storage.local` (not accessible to web pages).

### CSRF
- The only cookie-authenticated endpoints are `/api/auth/refresh` and `/api/auth/logout`. They require header `X-Requested-With: recipi-web` (a custom header forces a CORS preflight, which only `WEB_ORIGIN` passes) **and** check `Origin` equals `WEB_ORIGIN`. Spring's CSRF token mechanism is disabled (all other endpoints use bearer tokens).

### CORS
- Allowed origin: exactly `WEB_ORIGIN`. Credentials allowed. Methods `GET, POST, PUT, PATCH, DELETE`. Headers `Authorization, Content-Type, X-Requested-With, X-Request-Id`. Max age 600 s.
- Extension requests come from `chrome-extension://<id>` origin; they use bearer tokens and Chrome bypasses CORS for hosts listed in `host_permissions`, so no CORS rule is needed for them. Do **not** add a wildcard origin.

### WebSocket
- `setAllowedOrigins(WEB_ORIGIN)`. JWT required in STOMP `CONNECT` (`StompAuthInterceptor`). Every inbound `SEND` re-checks authorisation against the DB. Subscriptions are allowed only to `/user/queue/*` (interceptor rejects any other destination).

## Authorisation rules

"Any user" means any authenticated user. All profiles are public to authenticated users. Unauthenticated users can only sign up, log in, refresh, and call health.

| Resource | Read | Create | Update | Delete |
|---|---|---|---|---|
| Own account (`/api/me`) | self | — | self | — (not a feature) |
| Profiles, follower lists | any user | — | — | — |
| Follow edge | any user | self as follower | — | self as follower |
| Media | public URL once READY (unguessable key) | any user (own) | — | — (orphan cleanup job) |
| Recipe | any user | any user | see below | — |
| Library entry (`user_recipes`) | any user (rankings and to-make lists are public) | self | self (via cooks/ranking) | self |
| Ranking session | owner | owner | owner | owner |
| Cook log / COOKED post | any user | owner (via cooks) | — | post author (soft delete) |
| SAVED post | any user | system (on save) | — | system (on unsave) or author |
| Like | any user | any user | — | the liker |
| Comment | any user | any user | — | comment author **or** post author |
| Extension tokens | self | self | — | self |
| Conversation, messages | participants only | mutual followers | — | — |
| Read receipts | participants only | participant | participant | — |

**Recipe edit rules (`PATCH /api/recipes/{id}`):**
- `MANUAL`: only `created_by`.
- `BOOKMARK_ONLY`: any user who has the recipe in their library; the first successful edit sets `USER_COMPLETED` and `completed_by`.
- `USER_COMPLETED`: only `completed_by`.
- `PARSED`: nobody (imported content is read-only; re-import may refresh only from `BOOKMARK_ONLY`).

**Non-disclosure:** when a caller requests something they may not access (another user's ranking session, a conversation they're not in, another user's media `complete`), respond `404 NOT_FOUND`, not `403`, so IDs can't be probed.

Every rule above has at least one negative integration test (`*AuthorizationIT`) asserting the exact status and error code.

## Input validation

- Jakarta Bean Validation on every request record; `@Validated` controllers; size limits from `03-api-contract.md`.
- Strings are trimmed and normalised to NFC before validation. Reject strings containing NUL (`\u0000`).
- Unknown JSON fields are ignored; wrong types → `400 MALFORMED_REQUEST`.
- Request body limits: default 64 KB (`server.tomcat.max-swallow-size`, plus a filter checking `Content-Length`); `POST /api/saves/import` 600 KB. Larger → `413 PAYLOAD_TOO_LARGE`.
- URLs (`imageUrl`, `pageUrl`, `canonicalUrl`, `sourceUrl`): parsed with `java.net.URI`, scheme `http|https` only, host required, ≤ 2048 chars. The server never fetches them.
- Imported recipe text is reduced to plain text with Jsoup (`Jsoup.parse(s).text()`); no HTML is stored. The web app renders all user and imported content as text (React escaping); `dangerouslySetInnerHTML` is banned by ESLint rule `react/no-danger: error`.
- External recipe images are rendered with `referrerPolicy="no-referrer"` and `loading="lazy"`; Next.js `images.remotePatterns` is **not** used for them (plain `<img>`), so the app doesn't proxy arbitrary URLs.

## Content Security Policy (web)

Set in `next.config.ts` headers:
```
default-src 'self';
script-src 'self';                       (+ 'unsafe-eval' only in development)
style-src 'self' 'unsafe-inline';
img-src 'self' https: data: blob:;
connect-src 'self' <API origin> <WS origin>;
frame-ancestors 'none';
base-uri 'self';
form-action 'self';
```
Plus `X-Content-Type-Options: nosniff`, `Referrer-Policy: strict-origin-when-cross-origin`, `Permissions-Policy: camera=(), microphone=(), geolocation=()`. API responses add `X-Content-Type-Options: nosniff` and `Cache-Control: no-store` for authenticated responses.

## Rate limiting

Fixed-window counters in Redis (`INCR` + `EXPIRE` on first increment), key `rl:{rule}:{subject}:{windowStart}`. Implemented as `@RateLimited(rule = "...")` on controller methods plus a `HandlerInterceptor`; STOMP limits checked in `ChatService`. Exceeding → `429 RATE_LIMITED` with `Retry-After`. If Redis is unavailable, **fail open** and log ERROR (availability over strictness at this scale).

| Rule | Subject | Limit |
|---|---|---|
| `signup` | IP | 5 / hour |
| `login` | IP | 10 / minute |
| `login-account` | lowercase login identifier | 10 / 15 minutes |
| `refresh` | IP | 30 / minute |
| `import` | user | 30 / minute |
| `upload` | user | 20 / hour |
| `follow` | user | 60 / hour |
| `like` | user | 120 / minute |
| `comment` | user | 20 / minute |
| `conversation-create` | user | 20 / hour |
| `chat-send` | user | 30 / 10 seconds |
| `chat-typing` | user + conversation | 1 / second (drop silently) |
| `default-write` | user | 120 / minute (any other POST/PUT/PATCH/DELETE) |

Client IP: `X-Forwarded-For` first hop **only** when `server.forward-headers-strategy=framework` and the request comes through the trusted proxy (Railway / local nginx); otherwise the socket address. Load-test profile raises limits ×100.

## Upload limits and image handling

- Declared size 1 B – 10 MB; types JPEG, PNG, WebP only (declared and verified by magic bytes).
- Presigned PUT expires in 5 minutes; signed `Content-Type` and `Content-Length` so the client can't upload something different. On `complete`, the server `HEAD`s the object and rejects (`422 UPLOAD_MISMATCH`) if size differs.
- Decoding guard: reject images whose header declares width × height > 40 megapixels **before** full decode (decompression-bomb protection; read dimensions with `ImageReader` metadata first).
- Re-encode to JPEG quality 0.85 with no metadata (strips EXIF, including GPS). Outputs: `full` ≤ 1600 px long edge, `thumb` ≤ 480 px. Apply EXIF orientation before stripping.
- Delete the original `uploads/{id}` object after processing (also on failure; mark `FAILED`).
- Cleanup job (hourly): `PENDING` media older than 1 hour → delete objects, mark `FAILED`. Unreferenced `READY` `COOK_PHOTO` media older than 24 hours (not in any cook log or active session) → delete objects and row.
- Bucket policy: public read on `media/*` only; `uploads/*` private. CORS on the bucket allows `PUT` from `WEB_ORIGIN` only.

## Extension-specific

- Minimum permissions (`activeTab`, `scripting`, `storage`, `contextMenus`; host permission for the API only).
- The connect bridge checks `event.source === window` and exact `event.origin`, and the background verifies a single-use `state`.
- Injected functions treat page data as untrusted; the toast uses `textContent` and a closed Shadow DOM.
- The extension never reads cookies and never runs on pages until the user invokes it.

## Secrets and configuration

- Secrets only via environment variables; `.env` is git-ignored; `.env.example` documents every variable with safe local defaults.
- CI uses no production secrets. Railway holds prod secrets.
- Dependency hygiene: Dependabot (or Renovate) for Gradle, npm, Docker, GitHub Actions; `./gradlew dependencyCheckAnalyze` is optional, not CI-blocking.
