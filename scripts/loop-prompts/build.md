/goal Milestone {{M}} described in {{FILE}} is fully implemented on branch {{BRANCH}}.

How to work: before writing code, read AGENTS.md, {{FILE}}, and every spec section it references. Implement only that milestone's "In scope" list. Keep running notes in .loop/{{M}}-notes.md (decisions, done, next, blockers) and re-read them at the start of every turn. Work in small steps: migration, then service, then controller, then tests, then UI, then E2E. Run the relevant tests after each step and commit each green step with a Conventional Commit message.

Done means ALL of these hold, and your final message must show the evidence:
1. scripts/verify.sh was run after the last code change and its final output line is "VERIFY OK". Paste that last line.
2. .loop/{{M}}-checklist.md lists every "Acceptance criteria" and "Definition of done" item from {{FILE}}, each marked [x] with the name of the test or the command that proves it. Print the file.
3. `git status` is clean. Paste its output.
4. No test was skipped, disabled, or deleted. Files under spec/ changed only as AGENTS.md allows, with the reason in the commit message.

Or stop after {{MAX_TURNS}} turns. In that case, write what is blocking you to .loop/{{M}}-notes.md.
