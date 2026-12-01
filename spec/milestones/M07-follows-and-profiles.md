# M07 — Follows and public profiles

## Goal
Users find each other, follow and unfollow, and browse complete public profiles: ranked list, To make list, and posts. This creates the social graph the feed and DMs depend on.

## In scope
- Migration `V6__follows.sql`.
- Endpoints: `PUT/DELETE /api/users/{username}/follow`, `GET /api/users/{username}/followers|following`, `GET /api/users/{username}/posts`, profile `counts.followers/following` and all `viewer` fields (`isFollowing`, `followsYou`, `canMessage`), `viewerIsFollowing` in search and follower lists.
- On follow/unfollow: delete Redis key `feed:latest:{follower}` (no-op until M08, but wire it now via `FeedCacheInvalidator` with a no-op-safe implementation).
- Rate limit rule `follow`.
- Web:
  - Profile `/u/[username]`: header (avatar, display name, @username, bio, counts linking to follower/following pages, **Follow / Following** toggle with optimistic update; **Message** button visible when `canMessage`, disabled with tooltip "Coming soon" until M10), tabs **Ranked** (default) · **To make** · **Posts**.
  - `PostCard` component (used here and in M08): author row, relative time, for COOKED: photo, recipe title link, score badge, caption; for SAVED: compact row "saved **Recipe title**" with recipe thumbnail. Like/comment buttons render disabled until M09.
  - `/u/[username]/followers` and `/following` with follow buttons.
  - Nav search box (top of the sidebar): debounced (250 ms) user search with dropdown results (popover surface, `ListRow`s, matched prefix in `Highlight`); `/` focuses it, `Esc` closes then clears (`09-ui-ux.md` §8).
  - `/recipes/[id]` shows "Saved by N people" linking to a savers list (modal) using `/api/recipes/{id}/savers`.
  - UI per `09-ui-ux.md` §5: profile header, `PostCard` (divided, not boxed), `FollowButton` (primary only in the profile header; secondary in lists), follower/following/savers lists as `ListRow`s with `j`/`k`, modals use `ui/dialog`.

## Out of scope
Feed (M08), private accounts, blocking.

## Files to create / change
```
backend/src/main/resources/db/migration/V6__follows.sql
backend/src/main/java/com/recipi/follow/{Follow,FollowId,FollowRepository,FollowService,FollowController}.java
backend/src/main/java/com/recipi/user/{UserController,ProfileService}.java (counts, viewer)
backend/src/main/java/com/recipi/post/{PostController,PostService}.java (user posts, delete)
backend/src/main/java/com/recipi/feed/FeedCacheInvalidator.java
backend/src/test/java/com/recipi/follow/{FollowIT,FollowAuthorizationIT}.java
backend/src/test/java/com/recipi/post/{UserPostsIT,PostDeleteIT}.java
web/src/app/(app)/u/[username]/page.tsx (tabs), followers/page.tsx, following/page.tsx
web/src/features/profile/*, web/src/components/{PostCard,FollowButton,UserSearch,UserListItem}.tsx
e2e/tests/follow.spec.ts
```

## Acceptance criteria
- [ ] Follow is idempotent (twice → one row, 204 both times); unfollow idempotent; self-follow → 400 `CANNOT_FOLLOW_SELF`.
- [ ] Counts and `viewer` flags correct for: stranger, I follow them, they follow me, mutual, self.
- [ ] Followers/following lists paginate newest first with correct `viewerIsFollowing`.
- [ ] `GET /api/users/{username}/posts` returns COOKED and SAVED posts newest first, excludes soft-deleted.
- [ ] `DELETE /api/posts/{id}` by the author soft-deletes; by anyone else → 404.
- [ ] Web: follow button updates instantly and rolls back on error (test with a mocked 500); counts update after settle.
- [ ] Web: search "loa" shows matching users; selecting navigates to the profile.

## Tests required
- Integration: `FollowIT`, `FollowAuthorizationIT`, `UserPostsIT`, `PostDeleteIT`, profile viewer-flag matrix test.
- Web unit: `FollowButton` optimistic rollback; `UserSearch` debounce.
- E2E `follow.spec.ts`: user A follows B from search → B's profile shows Following, A appears in B's followers; A sees B's ranked list and posts.

## Definition of done
- [ ] All acceptance criteria covered by named tests.
- [ ] Full suite green locally and in CI.
