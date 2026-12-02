# 06 — Repository layout and coding standards

One Git repository (monorepo). Package manager for JS: **pnpm** workspaces. Java build: **Gradle (Kotlin DSL)** with the wrapper committed.

## Tool versions

Pin exact versions in M01 and record them in `AGENTS.md` → "Versions". Use the latest stable release at M01 within these lines:

| Tool | Line |
|---|---|
| Java | 21 (Temurin) |
| Spring Boot | 3.5.x |
| Gradle | 8.x |
| Node.js | 22 LTS (`.nvmrc`) |
| pnpm | 9.x (`packageManager` field) |
| Next.js | latest stable (App Router) |
| React Query | `@tanstack/react-query` v5 |
| Tailwind CSS | v4 (theme in `globals.css` `@theme`; no `tailwind.config`) |
| shadcn/ui | latest CLI (`shadcn`), style `new-york`, on `radix-ui` 1.x |
| UI libraries | `radix-ui`, `class-variance-authority`, `clsx`, `tailwind-merge`, `sonner`, `tw-animate-css` (shadcn's set) |
| Motion | `motion` latest (import from `motion/react`) |
| Icons | `lucide-react` latest |
| Fonts | Newsreader via `next/font/google`; Inter v4.1 self-hosted via `next/font/local` (`web/src/fonts/`, ADR 0002) (no package) |
| Postgres | `pgvector/pgvector:pg16` |
| Redis | `redis:7-alpine` |
| MinIO | `pgsty/minio` + `pgsty/mc` (from-source MinIO rebuilds; upstream images are no longer published — ADR 0002) |
| Testcontainers | latest 1.x |
| Playwright | latest |
| k6 | latest (`grafana/k6` image) |

## Tree

```
recipi/
├── AGENTS.md                      # agent instructions (authoritative)
├── CLAUDE.md                      # contains only: @AGENTS.md
├── README.md                      # human-facing: what it is, screenshots, results, how to run
├── spec/                          # this specification (kept in sync with code)
│   └── milestones/
├── docs/
│   ├── results.md                 # load-test and latency results (M12)
│   ├── manual-checks.md           # Dia manual checks
│   └── decisions/                 # ADRs if a spec decision changes (NNNN-title.md)
├── docker-compose.yml
├── .env.example
├── .github/workflows/ci.yml
├── package.json                   # pnpm workspace root (scripts only)
├── pnpm-workspace.yaml            # web, extension, e2e
├── .nvmrc
├── backend/
│   ├── build.gradle.kts
│   ├── settings.gradle.kts
│   ├── gradlew, gradle/
│   ├── Dockerfile
│   └── src/
│       ├── main/java/com/recipi/
│       │   ├── RecipiApplication.java
│       │   ├── common/            # ApiException, ErrorCode, ProblemDetails handler, Cursor, CursorCodec, Clock config, RequestIdFilter
│       │   ├── config/            # SecurityConfig, CorsConfig, WebSocketConfig, RedisConfig, S3Config, *Properties
│       │   ├── ratelimit/         # @RateLimited, RateLimitInterceptor, RedisRateLimiter
│       │   ├── auth/              # AuthController, AuthService, JwtService, JwtAuthFilter, RefreshToken*, PasswordPolicy
│       │   ├── exttoken/          # ExtensionToken*, ExtensionTokenAuthFilter, ExtensionTokenController
│       │   ├── user/              # User, UserRepository, MeController, UserController, ProfileService, ReservedUsernames
│       │   ├── follow/            # Follow, FollowRepository, FollowService, FollowController
│       │   ├── media/             # Media, MediaController, MediaService, ImageProcessor, ObjectStorage (interface), S3ObjectStorage
│       │   ├── recipe/            # Recipe, RecipeController, RecipeService, ImportController, ImportService, JsonLdRecipeParser, UrlNormalizer, IsoDurations
│       │   ├── library/           # UserRecipe, LibraryController, LibraryService
│       │   ├── ranking/           # RankingSession, RankingController, RankingService, RankingMath, CookService, CookLog
│       │   ├── post/              # Post, PostController, PostService, PostAssembler (entity → DTO with batch loading)
│       │   ├── feed/              # FeedController, FeedService, CandidateSource, FollowingCandidateSource, PopularCandidateSource, FeatureLoader, FeedScorer, DiversityFilter, FeedSnapshotStore, FeedProperties
│       │   ├── engagement/        # Like*, Comment*, LikeController, CommentController
│       │   ├── chat/              # Conversation*, Message*, ConversationController, ChatStompController, ChatService, ChatEventPublisher, ChatEventSubscriber, StompAuthInterceptor, SessionLimiter
│       │   └── observability/     # metrics binders, MDC filter
│       ├── main/resources/
│       │   ├── application.yml
│       │   ├── application-local.yml
│       │   ├── application-test.yml
│       │   ├── logback-spring.xml
│       │   └── db/migration/V1__… V8__…
│       └── test/java/com/recipi/
│           ├── support/           # IntegrationTest (base class, Testcontainers), TestData (builders), AuthHelper, StompTestClient
│           └── <same packages as main>   # *Test (unit), *IT (integration)
├── web/
│   ├── package.json
│   ├── next.config.ts
│   ├── tsconfig.json
│   ├── vitest.config.ts
│   ├── components.json            # shadcn/ui config (see spec/ui/README.md)
│   ├── src/
│   │   ├── app/                   # App Router routes (see below)
│   │   ├── components/            # shared UI: Avatar, ListRow, Highlight, EmptyState, PostCard, RecipeCard, ScoreBadge, TierPicker, ComparisonCard, ImageUpload, …
│   │   │   └── ui/                # shadcn/ui primitives, restyled (button, input, textarea, badge, dialog, popover, dropdown-menu, tooltip, tabs, sonner) — kebab-case file names
│   │   ├── features/              # feature modules: auth/, feed/, library/, ranking/, profile/, messages/, settings/
│   │   │   └── <feature>/         # hooks (useXxx.ts with React Query), components, api.ts
│   │   ├── lib/
│   │   │   ├── api/               # client.ts (fetch wrapper, refresh-on-401), types.ts (mirrors 03-api-contract), errors.ts
│   │   │   ├── auth/              # AuthProvider, token store (in memory), useSession
│   │   │   ├── ws/                # stomp client singleton, useChatSocket
│   │   │   ├── image/             # client-side resize before upload (max 2560 px, JPEG 0.9) — server still re-encodes
│   │   │   ├── fonts.ts           # next/font: Inter, Newsreader
│   │   │   ├── motion.ts          # shared motion transitions and variants
│   │   │   ├── keyboard.ts        # single-key shortcut hook (j/k, /) — 09-ui-ux.md §8
│   │   │   └── utils.ts           # cn()
│   │   └── test/                  # vitest setup
│   └── public/
├── extension/                     # see 05-browser-extension.md
├── e2e/
│   ├── package.json
│   ├── playwright.config.ts
│   ├── fixtures/                  # test data helpers, sites/ (static recipe pages), images/
│   └── tests/                     # *.spec.ts, one file per milestone feature
├── loadtest/
│   ├── lib/                       # auth.js, stomp.js (minimal STOMP frame encode/decode), config.js
│   ├── scenarios/                 # feed.js, engagement.js, import.js, chat.js, mixed.js
│   └── seed/                      # see M12
└── infra/
    ├── nginx-ws-lb.conf           # local 2-instance load balancer (compose profile "scale")
    └── railway.md                 # deployment notes
```

## Web routes (App Router)

| Route | Page | Auth |
|---|---|---|
| `/` | Feed (logged out → redirect `/login`) | yes |
| `/login`, `/signup` | Auth forms | no |
| `/extension/connect` | Extension connect page | yes |
| `/library` | Tabs: **To make** (list) · **Made** (ranked by tier) | yes |
| `/recipes/new` | Manual entry | yes |
| `/recipes/[id]` | Recipe detail + save / mark as made | yes |
| `/recipes/[id]/edit` | Edit / complete details | yes |
| `/cook/[entryId]` | Mark-as-made flow (photo → tier → comparisons → result) | yes |
| `/posts/[id]` | Post + comments | yes |
| `/u/[username]` | Profile: tabs Ranked · To make · Posts | yes |
| `/u/[username]/followers`, `/following` | Lists | yes |
| `/messages` | Inbox | yes |
| `/messages/[conversationId]` | Conversation | yes |
| `/settings` | Profile, avatar, connected extensions | yes |
| `/dev/import` | Paste JSON-LD to test import (development builds only; 404 in production) | yes |

All authenticated pages are client components wrapped by `AuthProvider`; no server-side data fetching with user tokens.

## Naming conventions

**Java**
- Packages by feature (above). Classes `PascalCase`; suffixes: `Controller`, `Service`, `Repository`, `Properties`, `Request`/`Response` (DTO records), `IT` (integration tests), `Test` (unit tests).
- DTOs are Java `record`s in a `dto` subpackage or nested in the controller; entities never leave the service layer.
- Endpoint DTO naming: `CreateCommentRequest`, `CommentResponse`.
- Constants `UPPER_SNAKE`. Config keys `recipi.<feature>.<kebab-name>`.

**TypeScript**
- Files: components `PascalCase.tsx`; hooks `useCamelCase.ts`; others `camelCase.ts`. Exception: shadcn/ui primitives in `components/ui/` keep shadcn's kebab-case names (`dropdown-menu.tsx`).
- Types mirror API names (`Post`, `LibraryEntry`, `RankingSessionResponse`).
- React Query keys: arrays starting with the feature: `["feed"]`, `["post", id]`, `["comments", postId]`, `["library", status]`, `["profile", username]`, `["conversations"]`, `["messages", conversationId]`.

**SQL**: see `02-data-model.md` conventions.

**Git**: Conventional Commits (`feat(feed): …`, `fix(ranking): …`, `test:`, `chore:`, `docs(spec): …`). One branch per milestone: `m05-extension`.

## Coding standards

**Backend**
- Constructor injection only; no field `@Autowired`.
- Controllers are thin: validate (`@Valid`), call one service method, map to response.
- Transactions on service methods (`@Transactional`); read paths `@Transactional(readOnly = true)`.
- All business errors thrown as `ApiException(ErrorCode, detail)`; one `@RestControllerAdvice` maps to Problem Details. Never return `ResponseEntity` with ad-hoc error bodies.
- No N+1 queries: list endpoints use batch loading (`PostAssembler` loads authors, recipes, cook logs, media, liked-by-viewer in one query each). An integration test asserts the query count for the feed (Hibernate statistics or datasource-proxy) ≤ 10 per page.
- Native SQL allowed (and preferred) for ranking shifts, feed candidates, and aggregates; keep them in repository interfaces with `@Query(nativeQuery = true)` or `JdbcClient`.
- Inject `java.time.Clock` everywhere time matters; tests use a fixed/mutable clock.
- `spring.jpa.open-in-view=false`. `ddl-auto=validate`.
- Formatting: Spotless with Google Java Format (AOSP style, 4-space indent). Build fails on violations.
- Logging: SLF4J, structured JSON in non-local profiles. Never log secrets, tokens, passwords, emails, message bodies, or comment bodies.

**Frontend (web + extension)**
- `strict: true` TypeScript; no `any` (ESLint `@typescript-eslint/no-explicit-any: error`).
- ESLint (Next.js config + typescript-eslint) and Prettier; CI fails on warnings.
- All server state through React Query; no global client state library. Local UI state with `useState`/`useReducer`.
- Optimistic updates for likes, follows, and sending messages; roll back on error.
- Accessible by default: semantic elements, labels on inputs, focus states, `alt` text on images, keyboard-operable comparison cards (←/→ to choose, `S` to skip), and the shortcuts in `09-ui-ux.md` §8.
- Visual language, tokens, components and motion: **`09-ui-ux.md`** (reference files in `spec/ui/`). Tailwind only (no CSS-in-JS); design tokens in `globals.css` (`@theme`); UI primitives from shadcn/ui in `components/ui/`; icons from `lucide-react` only; animation with `motion` (`motion/react`) only.
- Every user-visible error shows the API `detail` when present, else a generic message.

**Tests**
- Unit tests next to the logic they cover; integration tests use the shared `IntegrationTest` base with **singleton** Testcontainers (Postgres `pgvector/pgvector:pg16`, Redis, MinIO) started once per JVM, and each test cleans tables with `TRUNCATE … CASCADE`.
- Test names describe behaviour: `rejectsReplyToReply()`, `feedRanksFreshFollowedPostAboveOldOne()`.
- E2E tests create their own users via the API (unique usernames per run) and never depend on seed data.
