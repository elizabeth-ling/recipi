# AGENTS.md — Recipi

Instructions for any AI coding agent working in this repository. Read this file fully before every task.

## What this is

Recipi is a social network for home cooking ("Beli for recipes"): save recipes from any site with a Chrome/Dia extension, mark them as made with a photo, rank them with pairwise comparisons, and share with friends through a ranked feed, comments, and real-time DMs.

**The specification in `spec/` is the source of truth.** Read in this order: `spec/00-overview.md` → `01-architecture.md` → the section files relevant to your milestone → `spec/milestones/MXX-*.md`.

## How to work a milestone

1. Read the milestone file and every spec section it references. Don't start coding until you can list the endpoints, tables, and tests it requires.
2. Create branch `mXX-<short-name>` (e.g. `m06-ranking`).
3. Build in thin vertical steps: migration → repository → service → controller → tests → web UI → E2E. Run the relevant tests after each step.
4. Implement **only** what the milestone's "In scope" lists. If something from a later milestone seems needed, stop and leave a `// TODO(MNN): …` note instead of building it.
5. Before marking done: run the **full** verification below, then tick every acceptance checkbox and "Definition of done" item in the PR description, naming the test that proves each one.

## Hard rules

- **Run all tests (backend, web, extension, E2E) before marking a milestone done.** A milestone with any failing or skipped test is not done.
- **Never change the API contract (`spec/03-api-contract.md`) without updating the spec in the same commit**, with a one-line reason in the commit message. Same for the data model (`spec/02-data-model.md`) and algorithms (`spec/04-algorithms.md`).
- **Never edit a Flyway migration that has been merged.** Add a new `V<n>__*.sql` and update `spec/02-data-model.md`.
- Never weaken a security rule from `spec/08-security.md` to make a test pass.
- Never disable, skip (`@Disabled`, `test.skip`, `.only`), or delete a failing test to get green. Fix the cause.
- Never log secrets, tokens, passwords, emails, message bodies, comment bodies, captions, or raw JSON-LD.
- Never commit `.env`, credentials, or real user data. Test images and fixture pages must be generated or hand-written.
- Don't add dependencies beyond the fixed stack without a one-line justification in the PR; never add a dependency that duplicates an existing one's job.
- If the spec is ambiguous or contradictory, choose the simplest option consistent with `00-overview.md`'s decision log, implement it, and record the choice in `docs/decisions/NNNN-<title>.md` and the PR description.
- Keep `AGENTS.md` commands accurate. If you change how to build, test, or run something, update this file in the same PR.

## Commands

All commands run from the repository root unless noted.

### Setup (once)
```bash
cp .env.example .env
corepack enable && pnpm install
docker compose up -d postgres redis minio minio-init
```

### Run locally
```bash
pnpm dev:deps                       # docker compose up -d postgres redis minio minio-init
pnpm dev:api                        # cd backend && ./gradlew bootRun --args='--spring.profiles.active=local'
pnpm dev:web                        # pnpm --filter web dev  → http://localhost:3000
pnpm build:ext                      # pnpm --filter extension build → load extension/dist unpacked
pnpm --filter extension dev         # rebuild on change
docker compose --profile app up -d  # API + web in containers
```

### Test
```bash
cd backend && ./gradlew spotlessCheck test           # unit + integration (Testcontainers; Docker must be running)
cd backend && ./gradlew test --tests '*RankingAlgorithmTest'   # single class
pnpm --filter web lint && pnpm --filter web typecheck && pnpm --filter web test
pnpm --filter extension lint && pnpm --filter extension typecheck && pnpm --filter extension test
pnpm --filter extension build && pnpm --filter e2e test        # E2E needs API + web running (see Run locally)
```

### Full verification (required before "done")
```bash
scripts/verify.sh          # everything below, plus starting API + web for E2E; last line must be "VERIFY OK"
```
It runs `./gradlew spotlessCheck test bootJar`, `pnpm -r lint typecheck test build`, then starts `backend/build/libs/recipi-api.jar` and `next start` and runs `pnpm --filter e2e test`. Stop dev servers on ports 8080/3000 first. Keep this script in sync whenever build or test commands change.

### Agent loop (one milestone, unattended)
```bash
scripts/milestone-loop.sh M06     # build (/goal) → verify.sh → fresh-context review → fix (/goal), up to 3 rounds
```
Working files go in `.loop/` (git-ignored): `MXX-notes.md` (your running notes — keep them current), `MXX-checklist.md` (every acceptance/DoD item with the test that proves it), `MXX-review.md`, `MXX-feedback.md`, logs. When you are running inside a loop, the prompt you were given defines "done". Show the evidence it asks for in your final message.

### Formatting
```bash
cd backend && ./gradlew spotlessApply
pnpm -r format
```

### Load tests (M12)
```bash
docker compose --profile app --profile scale --profile observability up -d --build
cd backend && ./gradlew seed --args="--reset --users 1000" && cd ..
docker run --rm -i --network recipi_default -e BASE_URL=http://nginx:8088 -e WS_URL=ws://nginx:8088/ws \
  -v "$PWD/loadtest:/scripts" grafana/k6 run /scripts/scenarios/feed.js
# repeat for engagement.js, import.js, chat.js, mixed.js
```

## Conventions (summary — details in `spec/06-repository-layout.md`)

- Backend: package-by-feature under `com.recipi`; constructor injection; thin controllers; `@Transactional` services; `ApiException(ErrorCode, …)` for all business errors; DTOs are records; inject `Clock`; no N+1 queries; native SQL for ranking shifts and feed queries; Google Java Format (AOSP) via Spotless.
- Web: Next.js App Router, client components for authenticated pages, React Query for all server state (query keys start with the feature name), Tailwind only, strict TypeScript, no `any`, no `dangerouslySetInnerHTML`.
- UI: follow `spec/09-ui-ux.md` — shadcn/ui primitives in `web/src/components/ui/` restyled via tokens (copy from `spec/ui/`), `lucide-react` icons only, `motion` from `motion/react` only, yellow only for highlights / active state / the one primary action, no shadows except floating layers.
- Extension: MV3, plain TypeScript, no frameworks, only the Chrome APIs whitelisted in `spec/05-browser-extension.md` (so it works in Dia).
- Tests: `*Test` = unit, `*IT` = integration (Testcontainers singleton base `IntegrationTest`), E2E in `e2e/tests/*.spec.ts` creating their own data.
- Commits: Conventional Commits. One branch and one PR per milestone.

## Versions

Filled in during M01 with exact pinned versions:

| Tool | Version |
|---|---|
| Java | 21 (Temurin 21 in CI; 21.0.13 locally) |
| Spring Boot | 3.5.16 |
| Gradle | 8.14.8 (wrapper) |
| Node.js | 22.23.5 (`.nvmrc`) |
| pnpm | 9.15.9 (`packageManager`) |
| Next.js | 16.4.6 |
| React | 19.3.1 |
| @tanstack/react-query | 5.108.4 |
| Tailwind CSS | 4.3.5 |
| shadcn/ui (CLI) | 4.23.1 |
| radix-ui | 1.8.1 |
| motion | 14.14.0 |
| lucide-react | 1.85.0 |
| sonner | 2.0.8 |
| Postgres image | pgvector/pgvector:pg16 |
| Redis image | redis:7.4.12-alpine |
| MinIO image | pgsty/minio:RELEASE.2026-08-04T00-00-00Z, pgsty/mc:RELEASE.2026-11-12T00-00-00Z (ADR 0002) |
| Testcontainers | 1.21.4 |
| Playwright | 1.65.2 |
| k6 image | grafana/k6:2.4.0 |

## Milestone status

Update when a milestone is merged.

| Milestone | Status |
|---|---|
| M01 Skeleton | not started |
| M02 Auth and profiles | not started |
| M03 Media and avatars | not started |
| M04 Recipes and library | not started |
| M05 Browser extension | not started |
| M06 Mark as made and ranking | not started |
| M07 Follows and profiles | not started |
| M08 Feed v1 | not started |
| M09 Likes and comments | not started |
| M10 Direct messages | not started |
| M11 DM extras | not started |
| M12 Load testing and deploy | not started |
