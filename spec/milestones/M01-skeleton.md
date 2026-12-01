# M01 — Project skeleton

## Goal
A runnable, tested, CI-checked monorepo with three apps that do almost nothing: the API answers a health check, the web app shows it, the extension builds and loads. Every later milestone builds on these conventions.

## In scope
- Monorepo structure from `06-repository-layout.md` (only the folders/files listed below).
- Docker Compose with Postgres (`pgvector/pgvector:pg16`), Redis, MinIO, and a one-shot `minio-init` that creates bucket `recipi-media`, sets public-read on `media/*`, and sets bucket CORS allowing `PUT` from `http://localhost:3000`.
- Backend: Spring Boot app with `GET /api/health`, Flyway enabled (no migrations yet), actuator on port 8081, Spotless, Testcontainers base class.
- Web: Next.js + Tailwind + React Query + Vitest; home page displays API health.
- Web UI foundation (`09-ui-ux.md`): `shadcn init` (`components.json` per `spec/ui/README.md`), then copy `spec/ui/globals.css`, `fonts.ts`, `motion.ts`, `utils.ts`, and the `layout.tsx` / `providers.tsx` parts (font variables on `<html>`, `MotionConfig`, `TooltipProvider`, `Toaster`). Install `motion`, `lucide-react`, `radix-ui`, `class-variance-authority`, `clsx`, `tailwind-merge`, `sonner`, `tw-animate-css`. Add the `bg-accent` hover ban to `eslint.config.mjs` (`09-ui-ux.md` §5). The health page uses the tokens (body text, `text-display` title). Verify Inter's `cv11`/`ss01` render (ADR 0001 item 11).
- Extension: esbuild build producing `dist/` with manifest, a background worker that does nothing but register, and a popup that shows "Recipi" and the version.
- E2E: Playwright config and one smoke test.
- CI: GitHub Actions running all of the above.
- `AGENTS.md` and `CLAUDE.md` already exist at the repo root (shipped with this spec). Fill in the "Versions" section of `AGENTS.md`; don't otherwise change it.

## Out of scope
- Any database tables, auth, real UI, real extension behaviour.

## Files to create
```
README.md  .gitignore  .editorconfig  .nvmrc  .env.example
package.json  pnpm-workspace.yaml  docker-compose.yml  .github/workflows/ci.yml
backend/build.gradle.kts  backend/settings.gradle.kts  backend/gradlew(+gradle/)  backend/Dockerfile
backend/src/main/java/com/recipi/RecipiApplication.java
backend/src/main/java/com/recipi/common/HealthController.java
backend/src/main/java/com/recipi/common/RequestIdFilter.java
backend/src/main/resources/application.yml, application-local.yml, application-test.yml, logback-spring.xml
backend/src/main/resources/db/migration/.gitkeep
backend/src/test/java/com/recipi/support/IntegrationTest.java
backend/src/test/java/com/recipi/common/HealthControllerIT.java
web/package.json  web/next.config.ts  web/tsconfig.json  web/vitest.config.ts  web/eslint.config.mjs  web/.prettierrc
web/src/app/layout.tsx  web/src/app/page.tsx  web/src/app/globals.css  web/src/app/providers.tsx  web/components.json
web/src/lib/{fonts,motion,utils}.ts  web/src/components/ui/{sonner,tooltip}.tsx
web/src/lib/api/client.ts  web/src/lib/api/health.ts
web/src/lib/api/client.test.ts
extension/package.json  extension/tsconfig.json  extension/build.mjs  extension/manifest.template.json
extension/src/background.ts  extension/src/popup.html  extension/src/popup.ts  extension/src/popup.css
extension/src/lib/urls.ts  extension/test/urls.test.ts  extension/icons/{16,32,48,128}.png (simple generated placeholder)
e2e/package.json  e2e/playwright.config.ts  e2e/tests/smoke.spec.ts
```

## Details
- `GET /api/health` returns `{"status":"UP","version":"<project version>","commit":"<git sha or 'dev'>"}` (use Spring Boot `BuildProperties`/`GitProperties` with the `com.gorylenko.gradle-git-properties` plugin; fall back to `"dev"`).
- `RequestIdFilter` sets/echoes `X-Request-Id` and MDC `requestId` (contract in `03-api-contract.md`).
- `IntegrationTest`: abstract class, `@SpringBootTest(webEnvironment = RANDOM_PORT)`, `@ActiveProfiles("test")`, static singleton containers (Postgres `pgvector/pgvector:pg16`, Redis `redis:7-alpine`, MinIO) started in a static initializer, properties wired via `@DynamicPropertySource`. Provides `RestClient`/`WebTestClient` pointed at the random port.
- Web `client.ts`: `apiFetch<T>(path, init)` using `NEXT_PUBLIC_API_BASE_URL`, parses JSON, throws `ApiError` (with `status`, `code`, `detail`) for non-2xx Problem Details. The unit test covers success and a Problem Details error with a mocked `fetch`.
- Web home page (client component) shows `API: UP` or `API: unreachable` via React Query.
- Extension `urls.ts`: `isSupportedUrl(url: string): boolean` → true only for `http:`/`https:` and not `https://chromewebstore.google.com/*` or `https://chrome.google.com/webstore/*`. Tested.
- CI (`ci.yml`), triggered on push and PR:
  - `backend`: Temurin 21, Gradle cache, `./gradlew spotlessCheck test` (Testcontainers runs on the Ubuntu runner's Docker).
  - `web`: Node 22, pnpm cache, `pnpm --filter web lint typecheck test build`.
  - `extension`: `pnpm --filter extension lint typecheck test build`.
  - `e2e` (needs the three above): `docker compose up -d postgres redis minio minio-init`, build and start the API jar (`SPRING_PROFILES_ACTIVE=local`) and `next start`, wait for health, `pnpm --filter e2e exec playwright install --with-deps chromium`, `pnpm --filter e2e test`. Upload Playwright report on failure.
- `scripts/verify.sh`, `scripts/milestone-loop.sh`, and `scripts/loop-prompts/*` already exist (shipped with this spec). Make them executable (`chmod +x`). Configure Gradle so `bootJar` writes `backend/build/libs/recipi-api.jar` (`tasks.bootJar { archiveFileName.set("recipi-api.jar") }`). Add `.loop/` to `.gitignore`. M01 is done only when `scripts/verify.sh` ends with `VERIFY OK`.
- Root `package.json` scripts: `dev:deps`, `dev:api`, `dev:web`, `build:ext`, `test:all`, `e2e`. Every JS package (`web`, `extension`, `e2e`) has scripts `lint`, `typecheck`, `test`, `build`, `format` (no-ops where meaningless, e.g. `e2e` `build` echoes "nothing to build"), so `pnpm -r <script>` works.

## Acceptance criteria
- [ ] `docker compose up -d postgres redis minio minio-init` starts cleanly; `minio-init` exits 0; bucket `recipi-media` exists.
- [ ] `cd backend && ./gradlew bootRun --args='--spring.profiles.active=local'` starts; `curl localhost:8080/api/health` returns 200 with `status: "UP"`.
- [ ] `curl -i localhost:8080/api/health -H 'X-Request-Id: 2b1f0c1e-0000-4000-8000-000000000001'` echoes the same header.
- [ ] `curl localhost:8081/actuator/health` returns UP; port 8080 does not serve `/actuator/*` (404).
- [ ] `pnpm --filter web dev` serves `http://localhost:3000` showing `API: UP` while the API runs, `API: unreachable` when it doesn't.
- [ ] `pnpm --filter extension build` produces `extension/dist/` that loads unpacked in Chrome without errors; popup shows "Recipi" and `0.1.0`.
- [ ] All test commands in `AGENTS.md` pass locally, and `scripts/verify.sh` prints `VERIFY OK` as its last line.
- [ ] CI is green on the PR for this milestone.

## Tests required
- Backend integration: `HealthControllerIT` — 200, body fields present, request-id echo.
- Web unit: `client.test.ts` — success parse, Problem Details → `ApiError`.
- Extension unit: `urls.test.ts` — http/https true; chrome://, about:, file:, Web Store false.
- E2E: `smoke.spec.ts` — home page shows `API: UP`.

## Definition of done
- [ ] Every acceptance checkbox verified by running the command (paste outputs into the PR description).
- [ ] `./gradlew spotlessCheck test`, `pnpm -r lint typecheck test build`, and `pnpm --filter e2e test` all pass.
- [ ] `AGENTS.md` "Versions" section lists exact pinned versions.
- [ ] No TODOs left in code without a milestone reference (`// TODO(M04): …`).
