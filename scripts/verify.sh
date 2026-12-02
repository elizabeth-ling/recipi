#!/usr/bin/env bash
# Full verification for Recipi: format checks, all unit/integration tests, builds, and E2E.
# Prints "VERIFY OK" as the final line on success. Used by humans, agents, and scripts/milestone-loop.sh.
# Stop local dev servers (ports 8080/3000) before running.
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p .loop

API_PID=""; WEB_PID=""
cleanup() {
  [ -n "$API_PID" ] && kill "$API_PID" 2>/dev/null || true
  [ -n "$WEB_PID" ] && kill "$WEB_PID" 2>/dev/null || true
}
trap cleanup EXIT
step() { printf '\n=== %s\n' "$*"; }

wait_for() { # url, seconds
  for _ in $(seq 1 "$2"); do curl -sf "$1" >/dev/null && return 0; sleep 1; done
  echo "Timed out waiting for $1"; return 1
}

for port in 8080 3000; do
  if curl -s "http://localhost:$port" >/dev/null 2>&1; then
    echo "Port $port is already in use. Stop dev servers before running verify."; exit 1
  fi
done

step "Dependencies (Docker Compose)"
docker compose up -d postgres redis minio minio-init

step "Backend: spotlessCheck + tests"
(cd backend && ./gradlew --no-daemon spotlessCheck test bootJar)

step "JS packages: install, lint, typecheck, test, build"
pnpm install --frozen-lockfile
pnpm -r lint
pnpm -r typecheck
pnpm -r --filter '!e2e' test   # e2e's test needs the servers; it runs below
pnpm -r build

step "E2E: start API and web, run Playwright"
pnpm --filter e2e exec playwright install chromium
SPRING_PROFILES_ACTIVE=local java -jar backend/build/libs/recipi-api.jar > .loop/verify-api.log 2>&1 &
API_PID=$!
# exec so $WEB_PID is the Next.js server itself and cleanup actually stops it.
(cd web && exec ./node_modules/.bin/next start --port 3000) > .loop/verify-web.log 2>&1 &
WEB_PID=$!
wait_for http://localhost:8080/api/health 120 || { tail -50 .loop/verify-api.log; exit 1; }
wait_for http://localhost:3000 60 || { tail -50 .loop/verify-web.log; exit 1; }
pnpm --filter e2e test

echo
echo "VERIFY OK"
