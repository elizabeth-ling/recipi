# 0003 — M02 auth and profile choices

Status: accepted (2026-12-01). Milestone: `spec/milestones/M02-auth-and-profiles.md`.

## Decisions

| # | Decision | Reason |
|---|---|---|
| A1 | **`search` is a reserved username** (added to the list in `02-data-model.md`). | `GET /api/users/search` and `GET /api/users/{username}` share a path; a user named `search` would have an unreachable profile. |
| A2 | **Rate-limit multiplier `recipi.rate-limit.multiplier`**: 1 by default (production), 100 in the `local` profile. | `scripts/verify.sh` and E2E run the jar with the `local` profile and sign up many users from 127.0.0.1, and Redis keeps counters between runs, so the production `signup` limit (5/hour/IP) would fail repeated local runs. `08-security.md` already raises limits ×100 for load tests; this is the same mechanism. Integration tests use the real limits (multiplier 1) and flush Redis before each test. |
| A3 | **Passwords are NFC-normalised but never trimmed.** Other strings are NFC-normalised (globally, in Jackson) and trimmed per field. Strings containing NUL are `400 MALFORMED_REQUEST`. | `08-security.md` says strings are trimmed; trimming a password silently changes the secret the user chose. |
| A4 | **Password length is checked in code points by `PasswordPolicy`**, not by `@Size`. | One place for every password rule and its message; emoji count as one character. |
| A5 | **Search `limit` is clamped to 1–20** (default 20) instead of rejected. Results are ordered by `username COLLATE "C"`. | The contract only says "max 20". Byte order makes `_` sort deterministically and matches the `text_pattern_ops` index. |
| A6 | **`login-account` is checked in `AuthService`** (it needs the request body); its Redis key holds a SHA-256 prefix of the lowercased login, not the email or username. | The interceptor runs before the body is read; keeping emails out of Redis keys. |
| A7 | **Unsupported HTTP methods return `404 NOT_FOUND`**, like unknown paths. Non-`/api` paths are not authenticated, so they 404 instead of 401. | `03-api-contract.md` has no 405 code; "no such endpoint" is the same answer either way. Keeps `/actuator/*` a 404 on the API port (M01 test). |
| A8 | **CORS rejections (foreign `Origin`) are `403 FORBIDDEN` Problem Details**, written by a custom `CorsProcessor`. | The acceptance criterion requires `403 FORBIDDEN` for a foreign origin on refresh/logout; Spring's CORS filter rejects such requests before the controller with a plain-text body. |
| A9 | **`PATCH /api/me` rejects any `avatarMediaId` key, even `null`,** with `400 VALIDATION_FAILED` until M03. | Milestone: "field rejected with 400 until M03". |
| A10 | **Integration tests mint access tokens directly (`AuthHelper`) and insert users directly (`TestData`).** | Keeps tests independent of the login/signup rate limits; the real flows are covered by `AuthFlowIT`, `RefreshRotationIT` and `AuthRateLimitIT`. |
