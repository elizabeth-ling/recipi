# M12 — Seed data, load testing, observability, and deployment

## Goal
Produce the measurable, reproducible numbers for the resume (feed p95, concurrent WebSockets, message delivery latency, throughput) and ship the app to production on Railway with the extension ready to load.

## In scope
- **Seeder** (`backend` Gradle task `seed`, main class `com.recipi.tools.Seeder`, not part of the Spring app context): deterministic dataset per `07-performance-observability.md`, JDBC batch inserts, idempotent (`--reset` truncates first), prints row counts and duration. Seed media: `cook_logs.photo_media_id` is unique, so create one READY media row per cook log. Copy a generated placeholder JPEG to `media/{id}/full.jpg` and `thumb.jpg` for the first 500 rows only; the rest have no objects (their images 404 in the UI, which is fine because k6 never fetches images). No schema changes.
- `loadtest` Spring profile: raised rate limits (×100), `allow-bypass-header=true`, JSON logs, `debug-enabled=false`.
- Compose profiles:
  - `app`: API (built from `backend/Dockerfile`) + web.
  - `scale`: second API instance (`INSTANCE_ID=api-2`) + nginx (`infra/nginx-ws-lb.conf`, round-robin, WebSocket upgrade headers, `proxy_read_timeout 3600s`) on port 8088; resource limits from `07`.
  - `observability`: Prometheus (scrapes both instances' `:8081`) + Grafana with provisioned dashboard `infra/grafana/recipi.json`.
- **k6 scenarios** `feed.js`, `engagement.js`, `import.js`, `chat.js`, `mixed.js` with thresholds from `07`, shared `lib/` (login pool, STOMP frame helpers, config from env `BASE_URL`, `WS_URL`).
- `docs/results.md`: template + first full run (environment table, per-scenario summary table with p50/p95/p99, throughput, error rate, Grafana screenshots), and a short "What I learned / bottlenecks found / fixes made" section. If a target fails, profile (JFR or async-profiler), fix, re-run, and record before/after.
- **Production deployment** on Railway (`infra/railway.md` documents every step): services `api`, `web`, `postgres` (`pgvector/pgvector:pg16` image + volume), `redis`; R2 bucket with public custom domain for `media/*`, bucket CORS for the web origin; env vars from `01-architecture.md`; `COOKIE_SECURE=true`; health checks on `/api/health`; Flyway runs on API boot.
- GitHub Actions `deploy.yml`: on push to `main` after CI passes, trigger Railway deploys (Railway GitHub integration is acceptable instead — document which).
- Extension production build (`RECIPI_API_BASE_URL`/`RECIPI_WEB_BASE_URL` set to prod) zipped as a CI artifact `recipi-extension-<version>.zip`.
- README: product summary, GIFs (save via extension, ranking flow, chat), architecture diagram (Mermaid from `01`), headline results table linking to `docs/results.md`, how to run locally.

## Out of scope
Production load testing (only local numbers are published). Autoscaling. Custom domain purchase (use Railway-provided domains if none).

## Files to create / change
```
backend/src/main/java/com/recipi/tools/Seeder.java (+ SeedConfig, generators)
backend/build.gradle.kts (seed task)
backend/src/main/resources/application-loadtest.yml
backend/src/test/java/com/recipi/tools/SeederIT.java
docker-compose.yml (profiles app, scale, observability)
infra/nginx-ws-lb.conf  infra/prometheus.yml  infra/grafana/{provisioning/*, recipi.json}  infra/railway.md
loadtest/lib/{config.js,auth.js,stomp.js,jsonld-sample.json}
loadtest/scenarios/{feed.js,engagement.js,import.js,chat.js,mixed.js}
loadtest/README.md
.github/workflows/deploy.yml, .github/workflows/ci.yml (extension zip artifact)
docs/results.md  README.md
```

## Acceptance criteria
- [ ] `cd backend && ./gradlew seed --args="--reset --users 1000"` completes in < 3 minutes locally and prints counts within ±10% of the table in `07`; running it twice with the same seed produces identical row counts and identical usernames/follow edges (checksum printed).
- [ ] `SeederIT` seeds `--users 50` into Testcontainers and asserts all DB constraints hold (contiguous rank positions, score bands, mutual follows for every conversation).
- [ ] `docker compose --profile app --profile scale --profile observability up` brings up 2 API instances, nginx, Prometheus, Grafana; Grafana dashboard shows live metrics from both instances.
- [ ] Each k6 scenario runs to completion; thresholds pass or failures are documented with an analysis and a follow-up fix in `docs/results.md`.
- [ ] `chat.js` holds 1,000 concurrent WebSocket sessions across 2 instances for 5 minutes with `ws_unexpected_close == 0`, and reports `chat_delivery_ms` p95 separately for same-instance and cross-instance pairs.
- [ ] `docs/results.md` contains the environment table, results table, screenshots, and commit SHA.
- [ ] Production: web URL loads, signup/login works, extension built for prod connects and saves a real recipe page, a cook with photo shows in a second account's feed, DMs work between two accounts in two browsers.
- [ ] `/actuator/*` is not reachable from the public internet in production (management port not exposed).

## Tests required
- Integration: `SeederIT`.
- k6 scenarios themselves are the performance tests; `loadtest/README.md` gives exact run commands.
- Production smoke checklist executed manually and recorded in `docs/manual-checks.md` (date, URLs, pass/fail per item).

## Definition of done
- [ ] All acceptance criteria verified; results and manual checks recorded.
- [ ] Full CI suite green; deploy workflow (or Railway integration) deploys `main` successfully.
- [ ] README headline numbers match `docs/results.md`.
