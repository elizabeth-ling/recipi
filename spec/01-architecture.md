# 01 — Architecture

## Components

| Component | Tech | Responsibility |
|---|---|---|
| **Web app** (`web/`) | Next.js (App Router), TypeScript, React Query, Tailwind | All user-facing pages. Client-rendered for authenticated pages. Calls the API directly with CORS. |
| **Browser extension** (`extension/`) | Manifest V3, TypeScript, esbuild | Save the current page: extract JSON-LD + metadata from the DOM, send to API. Connect flow, popup, shortcut, context menu. |
| **API** (`backend/`) | Java 21, Spring Boot 3.5.x, Spring Web, Security, WebSocket/STOMP, Data JPA, Flyway | REST API, WebSocket endpoint, JSON-LD parsing, ranking, feed, auth, media processing. Stateless except for WebSocket sessions. |
| **PostgreSQL 16** | `pgvector/pgvector:pg16` image | Source of truth for all durable data. |
| **Redis 7** | | Feed snapshot cache, cuisine-affinity cache, rate-limit counters, chat event pub/sub between API instances. Nothing in Redis is the only copy of durable data. |
| **Object storage** | Cloudflare R2 (prod), MinIO (local/test) | User-uploaded photos. Public-read bucket for processed images; uploads land in a private `uploads/` prefix. |

## Component diagram

```mermaid
flowchart LR
    subgraph Browser["User's browser (Chrome or Dia)"]
        Page["Recipe page\n(any site)"]
        Ext["Recipi extension\nMV3 service worker"]
        Web["Recipi web app\nNext.js"]
    end

    subgraph Backend["Backend"]
        API1["API instance\nSpring Boot"]
        API2["API instance #2\n(load tests only)"]
    end

    PG[("PostgreSQL 16")]
    RD[("Redis 7")]
    R2[("R2 / MinIO\nobject storage")]

    Page -- "executeScript: read JSON-LD" --> Ext
    Ext -- "HTTPS REST\nBearer ext_ token" --> API1
    Web -- "HTTPS REST\nBearer JWT + refresh cookie" --> API1
    Web -- "WebSocket /ws\nSTOMP" --> API1
    Web -- "PUT photo\n(presigned URL)" --> R2
    Web -- "GET images\n(public URL)" --> R2
    API1 --> PG
    API1 --> RD
    API1 -- "S3 API" --> R2
    API2 --> PG
    API2 --> RD
    RD -- "pub/sub chat:events" --- API2
```

## Request flows

### F1 — Save a recipe from the extension

```mermaid
sequenceDiagram
    actor U as User
    participant X as Extension (service worker)
    participant P as Recipe page tab
    participant A as API
    participant DB as Postgres
    U->>X: Alt+Shift+S (or toolbar / context menu)
    X->>P: chrome.scripting.executeScript(extractPage)
    P-->>X: {url, canonicalUrl, jsonLd[], title, ogTitle, ogImage}
    X->>A: POST /api/saves/import (Bearer ext_…)
    A->>A: normalise URL, parse JSON-LD → RecipeDraft
    A->>DB: upsert recipe by canonical_url; insert user_recipes (TO_MAKE); insert SAVED post
    A-->>X: 201 {recipe, save, alreadySaved:false}
    X->>P: inject toast "Saved to To make"
```

### F2 — Mark as made with ranking

```mermaid
sequenceDiagram
    actor U as User
    participant W as Web app
    participant R2 as Object storage
    participant A as API
    participant DB as Postgres
    W->>A: POST /api/media/uploads {COOK_PHOTO, image/jpeg, bytes}
    A-->>W: {mediaId, uploadUrl}
    W->>R2: PUT uploadUrl (photo bytes)
    W->>A: POST /api/media/{id}/complete
    A->>R2: GET original → re-encode (strip EXIF) → PUT full + thumb
    A-->>W: {media READY}
    W->>A: POST /api/library/{entryId}/cooks {photoMediaId, caption, tier}
    A->>DB: create ranking_session (lo=0, hi=n)
    A-->>W: {session, comparison: {opponent}}
    loop up to 4 times
        U->>W: picks a dish
        W->>A: POST /api/ranking-sessions/{id}/answers {answer}
        A-->>W: next comparison OR result
    end
    A->>DB: (one transaction) shift positions, insert, recompute tier scores, cook_log, COOKED post, bump ranking_version
    A->>A: evict cuisine-affinity cache for user
```

### F3 — Direct message across two API instances

```mermaid
sequenceDiagram
    participant S as Sender (connected to API-1)
    participant A1 as API-1
    participant DB as Postgres
    participant RD as Redis pub/sub
    participant A2 as API-2
    participant R as Recipient (connected to API-2)
    S->>A1: STOMP SEND /app/chat.send {conversationId, clientMessageId, body}
    A1->>DB: authorise (participant + mutual follow), insert message
    A1-->>S: /user/queue/acks {clientMessageId, messageId}
    A1->>RD: PUBLISH chat:events {type:MESSAGE, recipients:[S,R], payload}
    RD-->>A1: event
    RD-->>A2: event
    A1->>S: /user/queue/messages (sender's other tabs)
    A2->>R: /user/queue/messages
```

Every instance subscribes to `chat:events` and calls `SimpMessagingTemplate.convertAndSendToUser(...)` for each recipient. If the recipient has no session on that instance, Spring drops the message locally. This "broadcast and let each instance filter" approach is correct and simple at ≤ 2 instances.

## Key decisions

### D1 — Feed: fan-out-on-read, not fan-out-on-write

**Options considered:**

| | Fan-out-on-write | Fan-out-on-read | Hybrid |
|---|---|---|---|
| Write cost | O(followers) Redis writes per post | O(1) | O(followers) for normal authors |
| Read cost | O(1) read of a precomputed list | One indexed query over followees' recent posts | Merge two sources |
| Ranked feeds | Still needs read-time scoring (recency decay changes order) | Scores at read time anyway | Scores at read time |
| Consistency work | Backfill on follow, removal on unfollow/delete | None | Both |

**Choice: fan-out-on-read** with a short-lived per-viewer snapshot in Redis.

**Justification:**
1. The feed is *ranked*, and the score depends on time decay and live engagement. Even with fan-out-on-write, the stored list is only a candidate set that must be re-scored on read. So write-time fan-out only saves the candidate query.
2. The candidate query is cheap at this scale: a viewer follows ~50 people (p99 ~300), each posts a few times per week, so the 14-day window is a few hundred rows fetched via the `(author_id, created_at DESC)` index. Measured target: p95 < 150 ms uncached.
3. Fan-out-on-write needs backfill when you follow someone, removal when you unfollow or a post is deleted, and a policy for high-follower accounts. That's complexity with no measurable benefit at 1k users.
4. **When to revisit:** if p95 uncached feed latency exceeds 150 ms or the candidate query exceeds ~2,000 rows for typical users (~50k+ users or heavy posters), move to hybrid fan-out-on-write into Redis sorted sets with a follower-count threshold. The `CandidateSource` interface (D2) makes that a new class, not a rewrite.

### D2 — Feed pipeline with pluggable candidate sources

```
FeedService.page(viewer, cursor)
  ├─ if cursor → read snapshot from Redis
  └─ else build snapshot:
       candidates = ∪ CandidateSource.candidates(viewer, ctx)   // FollowingCandidateSource, PopularCandidateSource
       features   = FeatureLoader.load(viewer, candidates)       // engagement, author affinity, cuisine affinity
       scored     = FeedScorer.score(candidates, features)       // formula in 04-algorithms.md
       ranked     = DiversityFilter.apply(scored)
       store top 200 ids in Redis (TTL 10 min)
```

Version 2 adds `EmbeddingCandidateSource` (pgvector nearest neighbours of the viewer's taste vector) and an `embeddingSimilarity` feature with its own weight. No existing class changes signature.

### D3 — Recipe import happens in the extension, parsing happens on the server

The extension runs a small function in the page (`chrome.scripting.executeScript`) that returns the raw text of every `<script type="application/ld+json">` plus a few `<meta>` values. The API parses them (`JsonLdRecipeParser`).

- **Why not fetch the URL server-side?** Many recipe sites put bot protection in front of their pages; the user's browser already has the rendered page. Server-side fetching of user-supplied URLs is also a classic SSRF risk we avoid entirely.
- **Why not parse in the extension?** One parser, in Java, unit-tested against fixture pages; parser fixes ship with a backend deploy instead of an extension store review.
- **Web-app-only users** can still use manual entry.

### D4 — Extension authentication

The extension never sees the web session. It holds an **extension token** (`ext_` + 43 base64url chars) with scopes `recipes:save` and `library:read`. See `05-browser-extension.md` for the connect flow and `08-security.md` for token handling.

### D11 — Real-time messaging

- Raw WebSocket at `/ws` (no SockJS), STOMP 1.2, heartbeats 10 s / 10 s.
- Spring's in-memory simple broker on each instance handles `/user/queue/*` delivery for sessions connected to that instance.
- Cross-instance delivery: a `ChatEventPublisher` publishes to Redis channel `chat:events`; a `ChatEventSubscriber` on every instance delivers to locally connected recipients.
- Messages are persisted in Postgres **before** the ack and the publish. Redis pub/sub is fire-and-forget; a client that misses an event (disconnect) catches up via `GET /api/conversations/{id}/messages` on reconnect.
- Typing indicators are never persisted; they travel through the same pub/sub channel.

**Why not a STOMP broker relay (RabbitMQ)?** The stack is fixed to Redis, and a full broker is overkill for 1k users.

### D12 — Auth tokens

- Access token: JWT HS256, 15-minute expiry, held in JavaScript memory only, sent as `Authorization: Bearer`.
- Refresh token: 256-bit random, opaque, stored as SHA-256 hash in Postgres, sent as `recipi_rt` httpOnly cookie scoped to `/api/auth`, 30-day expiry, rotated on every use, with reuse detection that revokes the whole token family.
- On page load the web app calls `POST /api/auth/refresh` to get an access token.

### D13 — Media pipeline

Uploads go straight from the browser to object storage with a presigned PUT, so the API never streams large request bodies. On `complete`, the API downloads the original (≤ 10 MB), checks magic bytes, decodes, resizes, re-encodes to JPEG (removing all metadata), writes `media/{id}/full.jpg` (max 1600 px long edge) and `media/{id}/thumb.jpg` (max 480 px), and deletes the original.

### D14 — Deployment

- **Production:** Railway project with four services: `api` (Docker image from `backend/Dockerfile`), `web` (Next.js), Postgres (use the `pgvector/pgvector:pg16` image as a Docker service with a volume), Redis. Images on Cloudflare R2 with a public bucket domain.
- **Domains:** `recipi.<domain>` for web, `api.recipi.<domain>` for the API. Same registrable domain, so the `SameSite=Lax` refresh cookie works with `credentials: "include"`.
- **Local:** Docker Compose runs Postgres, Redis, MinIO (+ bucket init), and optionally the API and web (`--profile app`), and a second API instance plus nginx load balancer (`--profile scale`) for load tests.

## Runtime configuration

All configuration is via environment variables. Backend reads them through `application.yml` placeholders bound to `@ConfigurationProperties` classes under `com.recipi.config`.

| Variable | Example | Used by |
|---|---|---|
| `DATABASE_URL` | `jdbc:postgresql://localhost:5432/recipi` | API |
| `DATABASE_USER` / `DATABASE_PASSWORD` | `recipi` / `recipi` | API |
| `REDIS_URL` | `redis://localhost:6379` | API |
| `JWT_SECRET` | 64+ random bytes, base64 | API |
| `S3_ENDPOINT` | `http://localhost:9000` | API |
| `S3_REGION` | `auto` | API |
| `S3_BUCKET` | `recipi-media` | API |
| `S3_ACCESS_KEY` / `S3_SECRET_KEY` | | API |
| `MEDIA_PUBLIC_BASE_URL` | `http://localhost:9000/recipi-media` | API (builds image URLs) |
| `WEB_ORIGIN` | `http://localhost:3000` | API (CORS, cookie) |
| `COOKIE_SECURE` | `false` locally, `true` in prod | API |
| `NEXT_PUBLIC_API_BASE_URL` | `http://localhost:8080` | Web |
| `NEXT_PUBLIC_WS_URL` | `ws://localhost:8080/ws` | Web |
| `RECIPI_API_BASE_URL` / `RECIPI_WEB_BASE_URL` | build-time | Extension (esbuild `define`) |
