# M06 — Mark as made and pairwise ranking

## Goal
The core Beli-style moment: a user moves a recipe from To make to Made by uploading a photo and choosing a tier, answers up to 4 "which did you like more?" questions, and sees the recipe land in their ranked list with a 1–10 score. Re-cooks adjust rank with one question.

## In scope
- Migration `V5__cooking_and_ranking.sql`.
- `RankingMath` (pure functions: `scoreFor`, `maxComparisonsFor`, re-cook shift) and `RankingService` / `CookService` per `04-algorithms.md` A1, including advisory lock, `ranking_version` check, single-transaction completion, score recompute.
- Endpoints: `POST /api/library/{entryId}/cooks` (both shapes), `GET/DELETE /api/ranking-sessions/{id}`, `POST /api/ranking-sessions/{id}/answers`, `GET /api/library?status=MADE`, `GET /api/users/{username}/rankings`, `DELETE /api/library/{entryId}` for MADE entries (removal algorithm).
- COOKED post creation (with cook log). `GET /api/posts/{id}` and `PostAssembler` (batch-loading DTO assembly) — needed to return `post` in the result. Until M09, `viewerHasLiked` is always `false` and counts are the stored zeros.
- Scheduled jobs: expire ACTIVE sessions past `expires_at` (every minute); orphaned COOK_PHOTO cleanup (hourly) from `08-security.md`.
- Profile counts `made` wired.
- Web:
  - `/recipes/[id]` **Mark as made** button (TO_MAKE) / **Cooked it again** (MADE) → `/cook/[entryId]`.
  - `/cook/[entryId]` flow, one step per screen:
    1. Photo (required; uses `ImageUpload` with purpose `COOK_PHOTO`) + caption.
    2. Tier picker: three large buttons **Loved it / It was fine / Didn't like it** (first cook) — or verdict picker **Better / About the same / Worse** (re-cook).
    3. Comparison screen: two cards side by side (new dish with the user's photo on the left, opponent with its recipe image + current score on the right), prompt "Which did you like more?", buttons for each card and **Too close to call**. Keyboard: ← / → / S. Progress dots showing `comparisonsDone / maxComparisons`.
    4. Result: score badge animates in, tier label, rank "#3 of 12 in Loved", buttons **View my rankings** and **Back to library**.
    - Reload mid-flow resumes via `GET /api/ranking-sessions/{id}` (session id kept in the URL `?session=`).
    - `409 RANKING_CHANGED` → toast "Your rankings changed in another tab — let's redo the comparisons" and restart with the same photo/caption/tier.
  - `/library` **Made** tab: three sections by tier, each an ordered list (rank number, thumbnail, title, score badge, times made).
  - Profile **Ranked** tab (default tab) with the same view for any user.
- `ScoreBadge` component: neutral per `09-ui-ux.md` §5 (no tier colour), one decimal, `aria-label` with the tier ("8.7, loved it").
- UI: tier/verdict picker, comparison cards, progress dots and the result step per `09-ui-ux.md` §5 "Ranking flow"; the result score uses `Highlight` with the sweep (`spec/ui/components/Highlight.tsx`) and `scoreReveal`; the Made list uses `ListRow` with `j`/`k`.

## Out of scope
Showing posts in a feed (M08), likes/comments (M09), cross-tier moves on re-cook (documented limitation).

## Files to create / change
```
backend/src/main/resources/db/migration/V5__cooking_and_ranking.sql
backend/src/main/java/com/recipi/ranking/{RankingMath,RankingSession,RankingSessionRepository,RankingService,RankingController,CookLog,CookLogRepository,CookService,CookController,RankingSessionExpiryJob,RankingProperties}.java
backend/src/main/java/com/recipi/library/{LibraryService,UserRecipeRepository}.java (positions, removal, MADE listing)
backend/src/main/java/com/recipi/post/{PostService,PostController,PostAssembler}.java
backend/src/main/java/com/recipi/media/MediaCleanupJob.java (orphans)
backend/src/test/java/com/recipi/ranking/{RankingMathTest,RankingAlgorithmTest,CookFlowIT,RecookIT,RankingConcurrencyIT,RankingAuthorizationIT,SessionExpiryIT}.java
backend/src/test/java/com/recipi/library/RemoveMadeEntryIT.java
web/src/app/(app)/cook/[entryId]/page.tsx
web/src/features/ranking/{PhotoStep,TierStep,VerdictStep,ComparisonStep,ResultStep,useRankingSession}.tsx
web/src/features/library/MadeList.tsx
web/src/components/{ScoreBadge,TierSection,Highlight}.tsx
e2e/tests/ranking.spec.ts
```

## Acceptance criteria
- [ ] All `RankingAlgorithmTest` cases from A1 pass (exact placement for n ≤ 15, ±4 for n = 100, SKIP behaviour, score table).
- [ ] First cook into an empty tier completes immediately with score 8.5 (LOVED), 5.5 (FINE: 5.45 rounded half-up), or 2.5 (DISLIKED: 2.45 rounded half-up).
- [ ] With 7 LOVED items, the flow asks exactly 3 questions; with 20 items, exactly 4.
- [ ] After completion: entry is MADE with correct tier/position/score, all other entries in the tier have recomputed scores, positions are contiguous `0..n-1`, `ranking_version` incremented, cook log and COOKED post exist, photo can't be reused (409 `MEDIA_IN_USE`).
- [ ] Two sessions for different recipes in the same tier, interleaved: the one finishing second gets 409 `RANKING_CHANGED` and the DB stays consistent.
- [ ] Double-submitting the same answer (same `opponentId` after the session advanced) → 400, no double step.
- [ ] Re-cook BETTER/SAME/WORSE moves by `max(1, round(0.1 n))` within bounds and never changes tier; `times_made` increments; new COOKED post with `isRecook: true`.
- [ ] Removing a MADE entry closes the gap and recomputes scores.
- [ ] Another user's session id → 404 on GET/answer/DELETE.
- [ ] Sessions past 30 min become EXPIRED via the job; answering one → 409 `SESSION_NOT_ACTIVE`.
- [ ] Web: full first-cook flow with 2 comparisons via keyboard; reload on the comparison step resumes at the same comparison; result shows the score; Made tab and profile Ranked tab show the new order.

## Tests required
- Unit: `RankingMathTest`, `RankingAlgorithmTest` (pure simulation with an oracle).
- Integration: `CookFlowIT`, `RecookIT`, `RankingConcurrencyIT`, `RankingAuthorizationIT`, `SessionExpiryIT`, `RemoveMadeEntryIT`, orphan media cleanup.
- Web unit: `ComparisonStep` keyboard handling; `useRankingSession` handles `RANKING_CHANGED`.
- E2E `ranking.spec.ts`: seed 3 LOVED dishes via API, then cook a 4th through the UI with keyboard answers, assert final order and score; re-cook BETTER moves it up one.

## Definition of done
- [ ] All acceptance criteria covered by named tests.
- [ ] Full suite green locally and in CI.
- [ ] A short GIF or screenshot sequence of the flow saved to `docs/media/ranking-flow.gif` (for the README).
