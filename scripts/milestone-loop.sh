#!/usr/bin/env bash
# Runs one milestone as an agent loop:
#   build (/goal) -> scripts/verify.sh (deterministic gate) -> fresh-context review -> fix (/goal) ... -> ready for you.
# Usage: scripts/milestone-loop.sh M06
# Env:   MAX_ROUNDS (default 3)   MAX_TURNS per goal (default 80)
# Run it inside a dev container or VM: the agent gets Bash without per-command approval.
set -euo pipefail
cd "$(dirname "$0")/.."

M="${1:?usage: scripts/milestone-loop.sh M06}"
FILE=$(ls spec/milestones/"$M"-*.md 2>/dev/null | head -1)
[ -n "$FILE" ] || { echo "No milestone file for $M"; exit 1; }
BRANCH=$(basename "$FILE" .md | tr '[:upper:]' '[:lower:]')
MAX_ROUNDS="${MAX_ROUNDS:-3}"
MAX_TURNS="${MAX_TURNS:-80}"
mkdir -p .loop

render() { # template file -> stdout with placeholders filled
  local t; t=$(cat "$1")
  t=${t//'{{M}}'/$M}; t=${t//'{{FILE}}'/$FILE}; t=${t//'{{BRANCH}}'/$BRANCH}; t=${t//'{{MAX_TURNS}}'/$MAX_TURNS}
  printf '%s' "$t"
}

run_agent() { # prompt, log name, allowed tools
  claude -p "$1" \
    --permission-mode acceptEdits \
    --allowedTools "$3" \
    --output-format stream-json --verbose > ".loop/$2.jsonl"
}

git switch "$BRANCH" 2>/dev/null || git switch -c "$BRANCH"
BUILD_TOOLS="Read,Edit,Write,Glob,Grep,Bash"
REVIEW_TOOLS="Read,Glob,Grep,Bash,Write"

for round in $(seq 1 "$MAX_ROUNDS"); do
  echo "== $M round $round: build"
  if [ "$round" -eq 1 ]; then
    run_agent "$(render scripts/loop-prompts/build.md)" "$M-r$round-build" "$BUILD_TOOLS"
  else
    run_agent "$(render scripts/loop-prompts/fix.md)" "$M-r$round-fix" "$BUILD_TOOLS"
  fi

  echo "== $M round $round: verify"
  if ! scripts/verify.sh > ".loop/$M-verify.log" 2>&1; then
    { echo "VERIFY FAILED (round $round). Last 80 lines of scripts/verify.sh output:"; tail -80 ".loop/$M-verify.log"; } > ".loop/$M-feedback.md"
    echo "   verify failed; feeding the log back"
    continue
  fi

  echo "== $M round $round: review (fresh context)"
  rm -f ".loop/$M-review.md"
  run_agent "$(render scripts/loop-prompts/review.md)" "$M-r$round-review" "$REVIEW_TOOLS"
  if grep -qx 'BLOCKING: none' ".loop/$M-review.md" 2>/dev/null; then
    echo
    echo "✅ $M passed verify and review on round $round."
    echo "   Next: push '$BRANCH', open a PR, read .loop/$M-checklist.md and .loop/$M-review.md, merge when happy."
    exit 0
  fi
  cp ".loop/$M-review.md" ".loop/$M-feedback.md"
  echo "   review found blocking issues; feeding them back"
done

echo "❌ $M not done after $MAX_ROUNDS rounds. Read .loop/$M-feedback.md and .loop/$M-notes.md, then steer it yourself."
exit 1
