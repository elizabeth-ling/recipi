# Recipi — recipe social network

Save recipes from any site with the browser extension, mark them as made with a photo, rank them
with pairwise comparisons, and share with friends. UI inspired by [Curius](https://curius.app/).

The specification lives in [`spec/`](spec/README.md); agent instructions are in [`AGENTS.md`](AGENTS.md).

## Run locally

Requirements: Docker, Java 21, Node 22 (`.nvmrc`) with Corepack.

```bash
cp .env.example .env
corepack enable && pnpm install
pnpm dev:deps     # Postgres, Redis, MinIO (+ bucket init)
pnpm dev:api      # API on http://localhost:8080 (actuator on :8081)
pnpm dev:web      # web on http://localhost:3000
pnpm build:ext    # then load extension/dist unpacked in Chrome or Dia
```

## Test

```bash
scripts/verify.sh   # everything: backend, web, extension, E2E — last line "VERIFY OK"
```
