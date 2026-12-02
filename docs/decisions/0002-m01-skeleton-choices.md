# 0002 — M01 skeleton choices

Status: accepted (2026-12-01). Milestone: `spec/milestones/M01-skeleton.md`.

## Decisions

| # | Decision | Reason |
|---|---|---|
| S1 | **MinIO images are `pgsty/minio` and `pgsty/mc`** (pinned release tags), in `docker-compose.yml` and in `IntegrationTest` (`support/Images.java`). | Upstream `minio/minio` and `minio/mc` are no longer published (Docker Hub says the repository doesn't exist, and quay.io returns 401). pgsty rebuilds MinIO from source and keeps the same CLI, env and health endpoints, so Testcontainers' `MinIOContainer` works as a compatible substitute. The product owner chose this option. |
| S2 | **Local CORS for browser PUTs is server-wide** (`MINIO_API_CORS_ALLOW_ORIGIN=${WEB_ORIGIN}` on the `minio` service), not a bucket CORS rule. | MinIO doesn't implement the bucket CORS API (`mc cors set` returns "not implemented"). The server-wide setting allows `WEB_ORIGIN` only; preflights from other origins get no `Access-Control-Allow-Origin`. Production storage (R2) still gets a bucket CORS rule allowing only `PUT` from `WEB_ORIGIN` (`08-security.md`). |
| S3 | **Inter is self-hosted via `next/font/local`** (`web/src/fonts/InterVariable-latin.woff2`, the official v4.1 file subset to Google's "latin" range with every OpenType feature kept). Newsreader stays on `next/font/google`. | ADR 0001 item 11: the latin subset that `next/font/google` serves has no `cv11` or `ss01` in GSUB (checked with fontTools on the built `.next/static/media` files). The self-hosted file has both, and `e2e/tests/smoke.spec.ts` checks that they change the rendered glyphs. No new dependency. |
| S4 | **The `bg-accent` lint regex ends in `(?![\w-])`, not `\b`.** | With `\b`, the rule flags `hover:bg-accent-hover`, which `spec/ui/components/ui/sonner.tsx` uses (correctly) for the yellow primary hover. `09-ui-ux.md` §5 is updated to match. |
| S5 | **The M01 manifest omits `content_scripts`.** Everything else is as in `05-browser-extension.md`. | `connect-bridge.js` is built in M05. A manifest that lists a missing content script fails to load unpacked. |
| S6 | **`scripts/verify.sh` runs `pnpm -r --filter '!e2e' test`** in the JS step, and installs Playwright's Chromium before the E2E step. | Every package has a `test` script, so `pnpm -r test` would run Playwright before the API and web servers are started. E2E still runs once, against the running servers. |
| S7 | **TypeScript 5.9.3 and ESLint 9.39.5**, not the newest majors (7.x and 10.x). | typescript-eslint 8.x supports TypeScript `<6.1`, and `eslint-plugin-react` (pulled in by `eslint-config-next`) supports ESLint up to 9.x. |
| S8 | **`CorsConfig` is added in M01** (allowing exactly `WEB_ORIGIN`, per `08-security.md`). | The home page calls `GET /api/health` from `localhost:3000` to `localhost:8080`. Without CORS, the browser blocks it and the page always shows "API: unreachable". |
| S9 | **`git.properties` holds only branch, commit id, abbreviated id and commit time.** | By default the plugin also writes the builder's name, email and hostname into the jar. |
