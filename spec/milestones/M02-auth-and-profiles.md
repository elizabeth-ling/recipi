# M02 — Auth and basic profiles

## Goal
A user can sign up, log in, stay logged in across reloads, edit their display name and bio, and view any user's (bare) profile page. Establishes security config, error handling, rate limiting, and the web app's auth plumbing.

## In scope
- Migration `V1__users_and_auth.sql` (verbatim from `02-data-model.md`).
- Endpoints: `POST /api/auth/signup|login|refresh|logout`, `GET/PATCH /api/me` (without `avatarMediaId` — field rejected with 400 until M03), `GET /api/users/{username}` (counts: followers/following/made/toMake all return 0 until later milestones wire them; `viewer` fields false except `isSelf`), `GET /api/users/search`.
- Global error handling (Problem Details + all error codes in `03-api-contract.md` that apply here).
- JWT filter, refresh-token rotation and reuse detection, CSRF header/origin check on refresh/logout, CORS.
- Rate limiting infrastructure (`@RateLimited`, Redis fixed window) with rules `signup`, `login`, `login-account`, `refresh`, `default-write`.
- Password policy incl. common-password list.
- Web: `/signup`, `/login`, `AuthProvider` (in-memory access token, refresh on load, refresh-and-retry once on `401 TOKEN_EXPIRED`, logout), app shell with a 220px left sidebar per `09-ui-ux.md` §4 (wordmark, Feed, Library, Messages placeholders, avatar menu with Profile/Settings/Log out as a dropdown at the bottom; below 768px a top bar opening the same nav in a sheet; sliding active indicator), `/settings` (display name + bio form), `/u/[username]` (header only: name, @username, bio).
- Route guard: authenticated routes redirect to `/login?next=<path>`.

## Out of scope
Avatars (M03), follows (M07), email verification, password reset.

## Files to create / change
```
backend/src/main/resources/db/migration/V1__users_and_auth.sql
backend/src/main/resources/security/common-passwords.txt
backend/src/main/java/com/recipi/common/{ApiException,ErrorCode,GlobalExceptionHandler,ProblemResponse}.java
backend/src/main/java/com/recipi/config/{SecurityConfig,CorsConfig,JwtProperties,AppProperties}.java
backend/src/main/java/com/recipi/ratelimit/{RateLimited,RateLimitInterceptor,RedisRateLimiter,RateLimitRule}.java
backend/src/main/java/com/recipi/auth/{AuthController,AuthService,JwtService,JwtAuthFilter,RefreshToken,RefreshTokenRepository,RefreshCookieFactory,PasswordPolicy}.java
backend/src/main/java/com/recipi/auth/dto/*.java
backend/src/main/java/com/recipi/user/{User,UserRepository,MeController,UserController,ProfileService,ReservedUsernames}.java
backend/src/test/java/com/recipi/support/{TestData,AuthHelper}.java
backend/src/test/java/com/recipi/auth/{AuthFlowIT,RefreshRotationIT,PasswordPolicyTest,JwtServiceTest,AuthRateLimitIT}.java
backend/src/test/java/com/recipi/user/{MeControllerIT,UserSearchIT,UserAuthorizationIT}.java
web/src/lib/auth/{AuthProvider.tsx,tokenStore.ts,useSession.ts,RequireAuth.tsx}
web/src/lib/api/{client.ts (refresh+retry),types.ts,errors.ts}
web/src/app/(auth)/login/page.tsx, (auth)/signup/page.tsx
web/src/app/(app)/layout.tsx (shell + guard), (app)/settings/page.tsx, (app)/u/[username]/page.tsx
web/src/components/{TextField,AppShell,Avatar}.tsx   (TextField = label + ui/input + error text)
web/src/components/ui/{button,input,textarea,dropdown-menu,popover,dialog}.tsx   (from spec/ui/components/ui/)
web/src/features/auth/*.test.tsx
e2e/tests/auth.spec.ts
```

## Acceptance criteria
- [ ] Signup with valid data returns 201, sets `recipi_rt` cookie (HttpOnly, SameSite=Lax, Path=/api/auth), and the body matches the contract.
- [ ] Signup with `Alex` as username stores `alex`; signup with `ad min`, `ab`, a reserved name, or a common password returns 400 with field errors.
- [ ] Duplicate email → 409 `EMAIL_TAKEN`; duplicate username (case-insensitive) → 409 `USERNAME_TAKEN`.
- [ ] Login with username or email works; wrong password and unknown user return identical 401 `INVALID_CREDENTIALS` bodies.
- [ ] Protected endpoints without a token → 401 `UNAUTHENTICATED`; with an expired token → 401 `TOKEN_EXPIRED`.
- [ ] Refresh rotates the cookie; using the old cookie again → 401 `REFRESH_TOKEN_INVALID` **and** the newest token in that family is also revoked.
- [ ] Refresh/logout without `X-Requested-With: recipi-web` or with a foreign `Origin` → 403 `FORBIDDEN`.
- [ ] 11th login attempt from one IP within a minute → 429 with `Retry-After`.
- [ ] `PATCH /api/me` updates display name and bio with validation; `GET /api/users/{username}` returns the profile; unknown username → 404.
- [ ] `GET /api/users/search?q=al` returns prefix matches ordered by username, max 20.
- [ ] Web: sign up → lands on `/` logged in; reload keeps you logged in; log out → `/login`; visiting `/settings` logged out redirects to `/login?next=/settings` and back after login.
- [ ] Access token never appears in `localStorage`, `sessionStorage`, or `document.cookie` (asserted in E2E).

## Tests required
- Unit: `PasswordPolicyTest`, `JwtServiceTest` (sign/verify/expiry/wrong-secret/wrong-typ), username normalisation.
- Integration: `AuthFlowIT` (signup/login/me/logout), `RefreshRotationIT` (rotation, reuse detection, expiry), `AuthRateLimitIT`, `MeControllerIT`, `UserSearchIT`, `UserAuthorizationIT` (cannot PATCH someone else — there is no such endpoint; assert `/api/me` only touches the caller), CSRF checks.
- Web unit: `AuthProvider` refreshes on mount and retries a 401 once; login form shows field errors from Problem Details.
- E2E `auth.spec.ts`: signup → reload → logout → login → settings update shows on profile.

## Definition of done
- [ ] All acceptance criteria demonstrated by tests (map each checkbox to a test name in the PR description).
- [ ] Full test suite green locally and in CI.
- [ ] `03-api-contract.md` unchanged, or updated in the same PR with the reason.
