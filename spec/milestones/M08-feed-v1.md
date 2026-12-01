# M08 — Ranked feed (version 1)

## Goal
The home page shows a ranked feed of COOKED and SAVED posts from people you follow (and popular posts when you follow few people), scored by recency, engagement, and affinity, with stable infinite scroll. Built as a candidate-source pipeline so v2 can add embeddings without a rewrite.

## In scope
- Everything in `04-algorithms.md` A3: `CandidateSource` interface, `FollowingCandidateSource`, `PopularCandidateSource`, `FeatureLoader`, `FeedScorer`, `DiversityFilter`, `FeedSnapshotStore` (Redis), cursor kinds `snap` and `chrono`, invalidation, cuisine-affinity cache with eviction on ranking changes.
- **Author interactions feature:** likes/comments tables arrive in M09. In this milestone `FeatureLoader` gets interactions from an `InteractionCountsProvider` interface whose only implementation returns an empty map. M09 replaces it with the real query. The scorer must already use the value.
- `FeedProperties` binding all constants (A3 table) under `recipi.feed.*`; `debug-enabled` and `allow-bypass-header` flags (both false by default; `local` profile sets `debug-enabled=true`).
- `GET /api/feed` per contract.
- Metrics `recipi.feed.build`, `recipi.feed.candidates`, `recipi.feed.snapshot.expired`.
- A datasource-proxy (or Hibernate statistics) assertion that building + hydrating one page runs ≤ 10 SQL statements.
- Web: `/` becomes the feed — infinite scroll with `useInfiniteQuery` and an `IntersectionObserver` sentinel, pull-to-refresh button "New posts" that refetches page 1, empty state for a user who follows nobody and sees no popular posts ("Follow people to fill your feed" + search box). In development, a small "why?" chip on each card shows the debug breakdown when present. UI per `09-ui-ux.md`: divided list in the 640px column, page-1 stagger only, `j`/`k` between posts, **New posts** as a floating secondary pill (the only non-layer shadow), `EmptyState` for the empty feed, debug chip as an outline `Badge`, no spinner (static "Loading…" caption at the sentinel).

## Out of scope
Likes/comments UI (M09), embeddings (v2), real-time feed updates.

## Files to create / change
```
backend/src/main/java/com/recipi/feed/{FeedController,FeedService,FeedProperties,CandidateSource,Candidate,FeedContext,FollowingCandidateSource,PopularCandidateSource,FeatureLoader,Features,InteractionCountsProvider,NoInteractionCountsProvider,CuisineAffinityService,FeedScorer,ScoredCandidate,DiversityFilter,FeedSnapshotStore,FeedCursor,FeedCursorCodec,FeedCacheInvalidator}.java
backend/src/main/java/com/recipi/ranking/CookService.java (evict affinity + feed latest after ranking changes)
backend/src/test/java/com/recipi/feed/{FeedScorerTest,DiversityFilterTest,FeedCursorCodecTest,CuisineAffinityServiceTest,FeedServiceIT,FeedPaginationIT,FeedQueryCountIT,FeedColdStartIT}.java
web/src/app/(app)/page.tsx (feed)
web/src/features/feed/{FeedList,useFeed,NewPostsButton,EmptyFeed,DebugChip}.tsx
e2e/tests/feed.spec.ts
```

## Acceptance criteria
- [ ] Every test listed under "Required tests" in A3 passes.
- [ ] Viewer's own posts appear in their feed.
- [ ] A viewer following 0 people with popular posts in the system sees POPULAR posts with `DISCOVERY_MULT` applied.
- [ ] Pages 1→3 via cursors contain no duplicates; after the snapshot is exhausted, `chrono` pages continue with followed posts not in the snapshot and end with `nextCursor: null`.
- [ ] An expired snapshot cursor returns a fresh first page (200, not an error) and increments `recipi.feed.snapshot.expired`.
- [ ] First-page requests within 60 s reuse the snapshot (Redis `feed:latest:{viewer}` hit); following someone or posting invalidates it.
- [ ] Changing your ranking (completing a cook) evicts `affinity:cuisine:{viewer}`.
- [ ] Like/comment counts in a page reflect the database at request time, not the snapshot time.
- [ ] Feed page build + hydrate executes ≤ 10 SQL statements (`FeedQueryCountIT`).
- [ ] `debug` field present only when `recipi.feed.debug-enabled=true`.
- [ ] Web: scrolling loads more pages; **New posts** refreshes; empty state shows for a brand-new user on an empty system.

## Tests required
- Unit: `FeedScorerTest` (formula, each A3 behaviour), `DiversityFilterTest`, `FeedCursorCodecTest`, `CuisineAffinityServiceTest` (shrinkage math).
- Integration: `FeedServiceIT` (ordering scenarios with a fixed `Clock`), `FeedPaginationIT`, `FeedQueryCountIT`, `FeedColdStartIT`.
- E2E `feed.spec.ts`: A follows B; B cooks a recipe via API; A's feed shows B's COOKED post at the top; scroll loads page 2 when > 20 posts exist.

## Definition of done
- [ ] All acceptance criteria covered by named tests.
- [ ] Full suite green locally and in CI.
- [ ] `EXPLAIN (ANALYZE)` of the FOLLOWING candidate query on the M12 seed data (or a 100k-post local seed if M12 isn't done) uses `posts_author_created_idx`; paste the plan into the PR.
