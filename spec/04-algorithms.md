# 04 — Algorithms

All constants below are defaults bound from `application.yml` via `@ConfigurationProperties` (`recipi.ranking.*`, `recipi.feed.*`) so tests and load tests can override them. Pseudocode uses 0-based indexing and integer division `//`.

---

## A1. Pairwise ranking

### Data

For user `u` and tier `t ∈ {LOVED, FINE, DISLIKED}`, the ranked list `L(u,t)` is the user's `user_recipes` rows with `status = MADE AND tier = t` ordered by `rank_position` ascending. Position 0 is the user's favourite in that tier. Positions are contiguous `0..n-1`.

### Tier score bands

| Tier | Top | Bottom |
|---|---|---|
| LOVED | 10.0 | 7.0 |
| FINE | 6.9 | 4.0 |
| DISLIKED | 3.9 | 1.0 |

```
function scoreFor(tier, i, n):            # i = position, n = tier size after the change
    (top, bottom) = BANDS[tier]
    raw = top - (top - bottom) * (i + 0.5) / n
    return roundHalfUp(raw, 1 decimal)
```

Compute with `BigDecimal` (not `double`) so half-up rounding is exact: FINE with n=1 is 5.45 → **5.5**, DISLIKED with n=1 is 2.45 → **2.5**.

Examples (LOVED): n=1 → 8.5. n=4 → 9.6, 8.9, 8.1, 7.4. n=10 → 9.9, 9.6, … 7.2. A score is never exactly the band edge, so tiers never collide.

After **any** change to `L(u,t)` (insert, move, remove), recompute and store `score` for every row in that tier (one `UPDATE … FROM (VALUES …)` statement), and increment `users.ranking_version`.

### Comparisons needed

Binary insertion into a list of `n` items needs `⌈log₂(n+1)⌉` comparisons for an exact position. We cap at `MAX_COMPARISONS = 4`:

```
function maxComparisonsFor(n):
    if n == 0: return 0
    return min(MAX_COMPARISONS, ceil(log2(n + 1)))
```

| Tier size n | 0 | 1 | 2–3 | 4–7 | 8–15 | 16+ |
|---|---|---|---|---|---|---|
| Comparisons | 0 | 1 | 2 | 3 | 4 | 4 (approximate) |

For `n ≥ 16`, after 4 comparisons the remaining interval has about `n/16` slots; we insert at its midpoint. Worst-case error is `⌈(n+1)/16⌉ / 2` positions — about 3 positions at n=100, under 0.1 points of score. Because users usually rank recent cooks against a growing list, this is an acceptable trade for a fast flow, and the user can re-rank later via a re-cook.

### Session state machine

```
state: ACTIVE --(answer, more comparisons left)--> ACTIVE
       ACTIVE --(answer, done) | SKIP-------------> COMPLETED
       ACTIVE --(DELETE)-------------------------> ABANDONED
       ACTIVE --(ranking_version mismatch)--------> ABANDONED (409 RANKING_CHANGED)
       ACTIVE --(now > expires_at, cleanup job)---> EXPIRED
```

### Start (first cook)

```
function startFirstCook(user, entry, photoMediaId, caption, tier):
    require entry.user_id == user.id and entry.status == TO_MAKE
    require media(photoMediaId) is owned by user, purpose COOK_PHOTO, status READY,
            not referenced by any cook_log or ACTIVE session
    require no ACTIVE session for entry           # else 409 ALREADY_ACTIVE_SESSION
    n = count(L(user, tier))
    session = new RankingSession(
        user, entry, tier,
        lo = 0, hi = n,                           # insertion index is in [lo, hi]
        comparisons_done = 0,
        max_comparisons = maxComparisonsFor(n),
        ranking_version = user.ranking_version,
        photo, caption,
        expires_at = now + 30 minutes)
    if session.max_comparisons == 0:
        return complete(session, insertAt = 0)
    session.opponent_id = L(user, tier)[(lo + hi) // 2].id
    save session
    return { session, comparison: opponent }
```

### Answer

```
function answer(user, sessionId, opponentId, ans):
    s = load session FOR UPDATE
    require s.user_id == user.id                  # else 404
    require s.status == ACTIVE                    # else 409 SESSION_NOT_ACTIVE
    if now > s.expires_at: s.status = EXPIRED; 409 SESSION_NOT_ACTIVE
    require opponentId == s.opponent_id           # else 400
    if user.ranking_version != s.ranking_version:
        s.status = ABANDONED; 409 RANKING_CHANGED

    mid = (s.lo + s.hi) // 2
    if ans == SKIP:
        return complete(s, insertAt = mid)        # "too close to call" → next to the opponent, above it
    if ans == NEW:      s.hi = mid                # new dish is better than L[mid] → goes above it
    if ans == EXISTING: s.lo = mid + 1            # new dish is worse → goes below it
    s.comparisons_done += 1

    if s.lo == s.hi or s.comparisons_done == s.max_comparisons:
        return complete(s, insertAt = (s.lo + s.hi) // 2)
    s.opponent_id = L(user, s.tier)[(s.lo + s.hi) // 2].id
    save s
    return { session: s, comparison: opponent }
```

### Complete (single transaction)

```
function complete(s, insertAt):
    BEGIN
      SELECT pg_advisory_xact_lock(hashtext('ranking:' || s.user_id))
      re-check users.ranking_version == s.ranking_version   # else ABANDONED + 409
      UPDATE user_recipes SET rank_position = rank_position + 1
        WHERE user_id = s.user_id AND tier = s.tier AND rank_position >= insertAt
      UPDATE user_recipes SET status = MADE, tier = s.tier, rank_position = insertAt,
             times_made = 1, first_made_at = now, last_made_at = now, score = <temp 5.5>
        WHERE id = s.user_recipe_id
      recomputeTierScores(s.user_id, s.tier)
      UPDATE users SET ranking_version = ranking_version + 1 WHERE id = s.user_id
      cook = INSERT cook_logs (is_recook=false, tier_at_cook=s.tier, score_at_cook=<new score>, photo, caption)
      post = INSERT posts (type=COOKED, cook_log_id=cook.id, recipe_id, author=s.user_id)
      s.status = COMPLETED; s.completed_at = now; s.cook_log_id = cook.id
    COMMIT
    after commit: evict Redis affinity:cuisine:{user}, feed:snap:{user}:*
    return { entry, post, previousScore: null }
```

### Re-cook

```
RECOOK_SHIFT_FRACTION = 0.10

function recook(user, entry, photoMediaId, caption, verdict):
    require entry.status == MADE (and photo rules as above)
    n = count(L(user, entry.tier)); p = entry.rank_position
    k = max(1, round(RECOOK_SHIFT_FRACTION * n))
    newPos = p                          if verdict == SAME
             max(0, p - k)              if verdict == BETTER
             min(n - 1, p + k)          if verdict == WORSE
    BEGIN (advisory lock as above)
      if newPos < p: UPDATE … SET rank_position = rank_position + 1 WHERE tier=… AND rank_position >= newPos AND rank_position < p
      if newPos > p: UPDATE … SET rank_position = rank_position - 1 WHERE tier=… AND rank_position > p AND rank_position <= newPos
      UPDATE entry SET rank_position = newPos, times_made += 1, last_made_at = now
      if newPos != p: recomputeTierScores; ranking_version += 1
      INSERT cook_logs (is_recook=true, recook_verdict=verdict, tier_at_cook, score_at_cook)
      INSERT posts (COOKED)
    COMMIT
    return { entry, post, previousScore: old score }
```

A re-cook never changes tier. To move a recipe across tiers, the user removes it from the library and re-saves it (documented limitation).

### Removal

```
function removeFromRanking(entry):   # used by DELETE /api/library/{id} when MADE
    UPDATE … SET rank_position = rank_position - 1 WHERE user_id=… AND tier=entry.tier AND rank_position > entry.rank_position
    DELETE entry
    recomputeTierScores; ranking_version += 1
```

### Required unit tests (RankingAlgorithmTest)

- `scoreFor` for n ∈ {1,2,4,10,100} at first/last positions; all scores within band; strictly decreasing with position.
- `maxComparisonsFor` table above.
- Simulated oracle: for n ∈ {0..15} and every true position, answering truthfully lands the dish at exactly the true position.
- For n = 100, every true position lands within ±4 of the truth with 4 comparisons.
- SKIP at the first comparison inserts at `n // 2`.

---

## A2. Recipe import (JSON-LD parsing and URL normalisation)

### URL normalisation (`UrlNormalizer.normalize(pageUrl, canonicalUrl)`)

```
1. candidate = canonicalUrl if canonicalUrl parses as http(s)
               and registrableDomain(canonicalUrl) == registrableDomain(pageUrl)
               else pageUrl
   # registrable domain via Guava InternetDomainName.topPrivateDomain()
2. scheme → "https"; host → lowercase, strip leading "www."; drop userinfo; drop default ports
3. drop fragment
4. remove query params whose name (lowercase) matches:
   utm_*, fbclid, gclid, dclid, msclkid, mc_cid, mc_eid, igshid, _ga, _gl, ref, ref_src, src, share, s_cid
5. sort remaining params by name then value; re-encode consistently (RFC 3986)
6. path: collapse duplicate "/", remove trailing "/" unless path == "/"
7. result length ≤ 2048, else reject (400)
sourceDomain = host after step 2
```

### Parsing (`JsonLdRecipeParser.parse(jsonLd[], pageUrl) → ParsedRecipe | null`)

```
nodes = []
for each block in jsonLd (max 20):
    text = strip ASCII control chars except \n\t
    json = Jackson parse with ALLOW_TRAILING_COMMA, ALLOW_COMMENTS, ALLOW_UNQUOTED_CONTROL_CHARS; on failure skip block
    collect(json)

function collect(x):
    if x is array: for each e: collect(e)
    if x is object:
        if isRecipe(x): nodes.add(x)
        if x has "@graph": collect(x["@graph"])
        if x has "mainEntity": collect(x["mainEntity"])
        if x has "mainEntityOfPage" and it is object: collect(it)

isRecipe(x): x["@type"] is a string or array containing one of
             "Recipe", "schema:Recipe", "http://schema.org/Recipe", "https://schema.org/Recipe"

if nodes empty: return null
node = argmax over nodes with non-blank "name" of (len(recipeIngredient), then first occurrence)
```

Field mapping (`clean(s)` = Jsoup text extraction (strips tags, decodes entities) → collapse whitespace → trim):

| Recipe field | Source property | Rules |
|---|---|---|
| title | `name` | `clean`, truncate 300. Required, else treat as not parsed. |
| description | `description` | `clean`, truncate 2000. |
| imageUrl | `image` | string \| `ImageObject{url|contentUrl}` \| array of either → first value that resolves (against pageUrl) to http(s) and ≤ 2048. |
| authorName | `author` | string \| `{name}` \| array → first `clean`ed name, ≤ 100. |
| ingredients | `recipeIngredient`, else `ingredients` | string → `[string]`; array → each `clean`, drop blanks, truncate each 500, max 100. |
| instructions | `recipeInstructions` | see below |
| cuisines | `recipeCuisine` | string → split on `,`; array; → lowercase `clean`, dedupe, ≤ 40 chars each, max 5. |
| categories | `recipeCategory` | same as cuisines. |
| yieldText | `recipeYield` | string \| number \| array (first) → string ≤ 100. |
| prepMinutes / cookMinutes / totalMinutes | `prepTime` / `cookTime` / `totalTime` | ISO-8601 duration (`PT1H30M`, `P0DT0H20M`, `PT90M`; allow fractional) → total minutes rounded; invalid or > 10080 → null. If total null and prep & cook non-null → prep + cook. |

Instructions flattening:
```
function steps(x, section = null):
    string        → split on newlines; each non-blank line → {section, text: clean(line)}
    array         → concat steps(e, section) for e in x
    HowToStep     → {section, text: clean(x.text ?? x.name)}       # @type HowToStep or object with "text"
    HowToSection  → steps(x.itemListElement, section = clean(x.name))
    other object with "text" → as HowToStep
truncate each text 2000; drop blanks; max 100
```

### Import decision

```
parsed = parser.parse(jsonLd, pageUrl)
url = normalize(pageUrl, canonicalUrl)
if parsed != null and (parsed.ingredients nonEmpty or parsed.instructions nonEmpty):
    status = PARSED
else:
    status = BOOKMARK_ONLY
    title = first non-blank of (parsed?.title, ogTitle, documentTitle, sourceDomain), clean, ≤ 300
    imageUrl = parsed?.imageUrl ?? ogImage (validated)

existing = recipes WHERE canonical_url = url
if existing is null:
    INSERT … ON CONFLICT (canonical_url) DO NOTHING; re-select   # race-safe
elif existing.import_status == BOOKMARK_ONLY and status == PARSED:
    overwrite existing content fields with parsed; import_status = PARSED
# PARSED / USER_COMPLETED / MANUAL recipes are never overwritten by import
then save for user (INSERT user_recipes ON CONFLICT (user_id, recipe_id) DO NOTHING) → alreadySaved
if newly saved: INSERT SAVED post
    ON CONFLICT (author_id, recipe_id) WHERE type = 'SAVED' AND deleted_at IS NULL DO NOTHING
    # the WHERE clause is required so Postgres can match the partial unique index
```

### Required fixtures

`backend/src/test/resources/jsonld/` holds real-world-shaped samples (written by hand, not copied from sites): `simple-recipe.json`, `graph-wrapped.json` (Yoast-style `@graph`), `array-type.json` (`"@type": ["Recipe","NewsArticle"]`), `howto-sections.json`, `string-instructions.json`, `image-object-array.json`, `html-entities.json`, `trailing-comma.json`, `no-recipe-article.json`, `multiple-recipes.json`. Each has an expected-output JSON next to it (`*.expected.json`), asserted field-by-field.

---

## A3. Feed ranking (version 1)

### Constants

| Name | Default | Meaning |
|---|---|---|
| `WINDOW_DAYS` | 14 | Candidate window for followed authors |
| `FOLLOWING_LIMIT` | 500 | Max candidates from followed authors |
| `POPULAR_WINDOW_DAYS` | 7 | Discovery window |
| `POPULAR_LIMIT` | 200 | Max discovery candidates |
| `MIN_FOLLOWING_FOR_NO_DISCOVERY` | 40 | If the following source returns fewer candidates, discovery is added |
| `HALF_LIFE_HOURS` | 24 | Recency half-life |
| `E_REF` | 50 | Engagement normaliser |
| `COMMENT_WEIGHT` | 3 | A comment counts as 3 likes |
| `W_RECENCY` | 0.50 | |
| `W_ENGAGEMENT` | 0.20 | |
| `W_AFFINITY` | 0.30 | |
| `W_AUTHOR` | 0.60 | Share of affinity from author relationship |
| `W_CUISINE` | 0.40 | Share of affinity from cuisine taste |
| `INTERACTION_REF` | 10 | Interactions in 30 days that saturate author affinity |
| `CUISINE_SHRINK_K` | 3 | Bayesian shrinkage for cuisine preference |
| `TYPE_MULT[COOKED]` | 1.00 | |
| `TYPE_MULT[SAVED]` | 0.60 | |
| `DISCOVERY_MULT` | 0.70 | For candidates from authors the viewer doesn't follow |
| `SNAPSHOT_SIZE` | 200 | Ranked IDs stored per snapshot |
| `SNAPSHOT_TTL` | 10 min | Snapshot lifetime in Redis |
| `SNAPSHOT_REUSE` | 60 s | A first-page request reuses a snapshot younger than this |
| `PAGE_MAX_PER_AUTHOR` | 2 | Diversity: max posts per author per page |
| `PAGE_MAX_SAVED_PER_AUTHOR` | 1 | Diversity: max SAVED posts per author per page |

### Candidate sources

```
interface CandidateSource { String name(); List<Candidate> candidates(UUID viewer, FeedContext ctx); }
record Candidate(UUID postId, UUID authorId, PostType type, Instant createdAt,
                 int likeCount, int commentCount, UUID recipeId, String source)

FollowingCandidateSource ("FOLLOWING"):
    SELECT p.* FROM posts p
    WHERE p.deleted_at IS NULL
      AND p.created_at > now() - WINDOW_DAYS
      AND p.author_id IN (SELECT followee_id FROM follows WHERE follower_id = :viewer UNION SELECT :viewer)
    ORDER BY p.created_at DESC LIMIT FOLLOWING_LIMIT

PopularCandidateSource ("POPULAR"), only if FOLLOWING returned < MIN_FOLLOWING_FOR_NO_DISCOVERY:
    SELECT p.* FROM posts p
    WHERE p.deleted_at IS NULL AND p.type = 'COOKED'
      AND p.created_at > now() - POPULAR_WINDOW_DAYS
      AND p.author_id <> :viewer
    ORDER BY (p.like_count + COMMENT_WEIGHT * p.comment_count) DESC, p.created_at DESC
    LIMIT POPULAR_LIMIT

# v2: EmbeddingCandidateSource ("SIMILAR") — not built.
```

Merge: union by `postId`; if a post comes from several sources, keep `FOLLOWING`.

### Features

Loaded in bulk (one query per feature, never per candidate):

```
followedAuthors   = set of followee_ids of viewer
interactions[a]   = count of viewer's likes on a's posts + count of viewer's non-deleted comments on a's posts,
                    both within the last 30 days, for authors a in the candidate set (one grouped query)
cuisinePref[c]    = from viewer's MADE entries (cached in Redis "affinity:cuisine:{viewer}", TTL 10 min, evicted on ranking change):
                       for each cuisine c over recipes the viewer has MADE:
                           n_c = number of such recipes with cuisine c
                           m_c = mean over them of (score - 5.5) / 4.5        # maps 1..10 → -1..1
                           cuisinePref[c] = m_c * n_c / (n_c + CUISINE_SHRINK_K)
recipeCuisines[r] = cuisines of candidate recipes (one query)
```

### Scoring

```
function score(c, viewer, now):
    ageHours   = max(0, (now - c.createdAt) in hours)
    recency    = 2 ^ (-ageHours / HALF_LIFE_HOURS)                                  # 1.0 → 0.5 at 24 h → 0.25 at 48 h

    e          = c.likeCount + COMMENT_WEIGHT * c.commentCount
    engagement = min(1.0, ln(1 + e) / ln(1 + E_REF))

    follows    = 1.0 if c.authorId in followedAuthors or c.authorId == viewer else 0.0
    inter      = min(1.0, interactions[c.authorId] / INTERACTION_REF)
    authorAff  = 0.5 * follows + 0.5 * inter

    prefs      = [cuisinePref[x] for x in recipeCuisines[c.recipeId] if x in cuisinePref]
    cuisineAff = 0.5 if prefs empty else (max(prefs) + 1) / 2                     # → 0..1, neutral 0.5

    affinity   = W_AUTHOR * authorAff + W_CUISINE * cuisineAff

    base  = W_RECENCY * recency + W_ENGAGEMENT * engagement + W_AFFINITY * affinity
    mult  = TYPE_MULT[c.type] * (DISCOVERY_MULT if c.source != FOLLOWING else 1.0)
    return base * mult
```

Ties are broken by `createdAt` desc, then `postId` desc (deterministic).

### Diversity filter

```
function diversify(sortedCandidates):
    out = []; deferred = []
    for page in chunks of 20 positions being filled:
        perAuthor = {}; savedPerAuthor = {}
        take candidates in order (from deferred first, then remaining); skip (move to deferred) if
            perAuthor[author] == PAGE_MAX_PER_AUTHOR or
            (type == SAVED and savedPerAuthor[author] == PAGE_MAX_SAVED_PER_AUTHOR)
        until page has 20 items or input exhausted
    append any leftover deferred items at the end, in score order
    return first SNAPSHOT_SIZE
```

### Pagination with snapshots

Scores change over time, so offset pagination over a live ranking would duplicate or skip posts. We paginate over a frozen snapshot.

```
GET /api/feed?cursor=…

if cursor is null:
    snap = Redis GET "feed:latest:{viewer}" → snapshotId if created < SNAPSHOT_REUSE ago
    if none: build snapshot → ids[], snapshotId = random UUID
             Redis SET "feed:snap:{viewer}:{snapshotId}" = ids (JSON array) EX SNAPSHOT_TTL
             Redis SET "feed:latest:{viewer}" = {snapshotId, createdAt} EX SNAPSHOT_REUSE
    offset = 0
elif cursor.kind == "snap":
    ids = Redis GET "feed:snap:{viewer}:{cursor.snapshotId}"
    if missing (expired): respond 200 with items from a fresh snapshot (cursor treated as null)
    offset = cursor.offset
elif cursor.kind == "chrono":
    → chronological fallback below

page = hydrate(ids[offset : offset + limit])        # one query for posts + joins; skips posts deleted since
if offset + limit < len(ids): nextCursor = {kind:"snap", snapshotId, offset: offset + limit}
else: nextCursor = {kind:"chrono", snapshotId, before: null, beforeId: null}

Chronological fallback ("chrono"): followed authors' (+ own) non-deleted posts, newest first, with
(created_at, id) < (before, beforeId) when those are set, EXCLUDING ids contained in snapshot {snapshotId}
(if the snapshot has expired, no exclusion — a few repeats are acceptable). Page size = limit.
nextCursor = {kind:"chrono", snapshotId, before: last.createdAt, beforeId: last.id}, or null when fewer than
`limit` rows came back. This guarantees every followed post is reachable by scrolling, including lower-scored
posts that didn't make the 200-item snapshot.
```

Hydration reads `like_count`, `comment_count`, and `viewerHasLiked` live from Postgres, so counts are always current even inside a snapshot.

**Invalidation:** delete `feed:latest:{viewer}` when the viewer follows/unfollows someone or creates a post. Other users' new posts appear after at most `SNAPSHOT_REUSE` (60 s) — acceptable.

### Required tests (FeedScorerTest, FeedServiceIT)

- Recency halves at exactly 24 h; engagement saturates at E_REF; affinity neutral when no data.
- A fresh post from a followed author outranks a 3-day-old post with identical engagement.
- A post with 30 likes outranks an otherwise identical post with 0 likes of the same age.
- Cuisine preference: viewer who LOVED 5 Thai recipes ranks a Thai post above an identical Italian post.
- SAVED post ranks below an otherwise identical COOKED post.
- Diversity: 10 high-scoring posts by one author → max 2 on page 1.
- Pagination: pages 1–3 have no duplicate IDs; a post created between page requests doesn't appear mid-snapshot.
- New user following nobody gets POPULAR candidates.

### Version 2 extension point (not built)

- Add `EmbeddingCandidateSource`: viewer taste vector = score-weighted mean of embeddings of recipes they've made (LOVED weighted highest); query `ORDER BY embedding <=> :taste LIMIT 200` for recent posts' recipes.
- Add feature `similarity ∈ [0,1]` and weight `W_SIMILARITY`; re-normalise weights. `FeedScorer` reads weights from config, so this is a config + one class change.
