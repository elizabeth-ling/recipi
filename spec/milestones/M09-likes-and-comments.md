# M09 — Likes and threaded comments

## Goal
Users like posts and hold conversations in comments with one level of replies. Engagement feeds back into feed ranking (engagement score and author affinity).

## In scope
- Migration `V7__engagement.sql`.
- Endpoints: `PUT/DELETE /api/posts/{id}/like`, `GET /api/posts/{id}/likes`, `GET /api/posts/{id}/comments`, `GET /api/comments/{id}/replies`, `POST /api/posts/{id}/comments`, `DELETE /api/comments/{id}`.
- Denormalised counters (D8): in the same transaction as the like/comment write, `UPDATE posts SET like_count = like_count + 1 …` (only when the like row was actually inserted/deleted — use `INSERT … ON CONFLICT DO NOTHING` and check the affected row count). Same for `comment_count` and `comments.reply_count`. Deleting a comment decrements `comment_count` (and parent's `reply_count` if it's a reply).
- Depth rule and comment deletion rules (comment author or post author).
- `viewerHasLiked` in `PostAssembler` (batch query).
- Replace `NoInteractionCountsProvider` with `SqlInteractionCountsProvider` (one grouped query over likes + comments in the last 30 days for the candidate authors).
- Rate limit rules `like`, `comment`.
- Web: like button with optimistic toggle and count on `PostCard`; "N likes" opens a likers modal; `/posts/[id]` page with the post, comment list (top-level oldest first, first 3 replies inline, "View N more replies" expands via `/replies`), comment composer (Enter to submit, Shift+Enter newline, 1000 char counter), Reply action on top-level comments only (replying to a reply targets its parent and prefixes `@username `), Delete action where allowed, deleted comments render as "Comment deleted". Comment count on `PostCard` links to the post page. UI per `09-ui-ux.md` §5 "Engagement": like as an icon button with `aria-pressed` and yellow fill when liked, likers modal via `ui/dialog`, composer's **Post** as the page's one primary button, new and deleted comments animate with enter/exit and `layout`.

## Out of scope
Notifications, editing comments, liking comments, mentions linking.

## Files to create / change
```
backend/src/main/resources/db/migration/V7__engagement.sql
backend/src/main/java/com/recipi/engagement/{Like,LikeRepository,LikeService,LikeController,Comment,CommentRepository,CommentService,CommentController}.java
backend/src/main/java/com/recipi/engagement/dto/*.java
backend/src/main/java/com/recipi/feed/SqlInteractionCountsProvider.java (and remove the no-op bean)
backend/src/main/java/com/recipi/post/PostAssembler.java (viewerHasLiked)
backend/src/test/java/com/recipi/engagement/{LikeIT,LikeConcurrencyIT,CommentIT,CommentAuthorizationIT}.java
backend/src/test/java/com/recipi/feed/FeedEngagementIT.java
web/src/app/(app)/posts/[id]/page.tsx
web/src/features/engagement/{LikeButton,LikersModal,CommentList,CommentItem,CommentComposer,useLike,useComments}.tsx
e2e/tests/engagement.spec.ts
```

## Acceptance criteria
- [ ] Like/unlike idempotent; `likeCount` returned is correct.
- [ ] 50 concurrent likes from 50 users → `like_count = 50` exactly; 50 concurrent like+unlike pairs from one user → final state consistent with the last committed operation and count matches `COUNT(*)` of likes.
- [ ] Comments: create top-level, reply to top-level, reply to a reply → 400 `COMMENT_DEPTH_EXCEEDED`; parent from another post → 404.
- [ ] `comment_count` and `reply_count` stay equal to the true counts of non-deleted rows after any sequence of creates/deletes (property-style test with 200 random operations).
- [ ] Comment delete allowed for comment author and post author; others → 404; deleted comment shows `body: null, deleted: true` and replies remain.
- [ ] Likes/comments on a deleted post → 404.
- [ ] Feed: a post with more likes ranks higher (engagement); a viewer who frequently likes author X sees X's posts boosted (author affinity) — `FeedEngagementIT`.
- [ ] Web: like toggles instantly and survives reload; comment thread renders with replies; delete works; "View more replies" loads the rest.

## Tests required
- Integration: `LikeIT`, `LikeConcurrencyIT`, `CommentIT` (incl. counter property test), `CommentAuthorizationIT`, `FeedEngagementIT`.
- Web unit: `LikeButton` optimistic + rollback; `CommentComposer` key handling and limit.
- E2E `engagement.spec.ts`: A likes and comments on B's post from the feed; B replies; A sees the reply on the post page; A deletes their comment.

## Definition of done
- [ ] All acceptance criteria covered by named tests.
- [ ] Full suite green locally and in CI.
