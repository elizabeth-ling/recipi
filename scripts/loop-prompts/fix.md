/goal Every problem listed in .loop/{{M}}-feedback.md is resolved for milestone {{M}} ({{FILE}}) on branch {{BRANCH}}.

How to work: read AGENTS.md, .loop/{{M}}-notes.md, and .loop/{{M}}-feedback.md first. The feedback is either a failing scripts/verify.sh log or a reviewer's BLOCKING list. Fix the root cause of each item. Never skip, disable, or delete tests, and never weaken a spec rule to get to green. Update .loop/{{M}}-notes.md and .loop/{{M}}-checklist.md as you go, and commit each fix.

Done means ALL of these hold, and your final message must show the evidence:
1. Each feedback item is listed in your final message with the commit that fixes it.
2. scripts/verify.sh was run after the last code change and its final output line is "VERIFY OK". Paste that last line.
3. .loop/{{M}}-checklist.md is complete, with every item marked [x] and its proof. Print the file.
4. `git status` is clean.

Or stop after {{MAX_TURNS}} turns. In that case, write what is blocking you to .loop/{{M}}-notes.md.
