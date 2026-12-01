# 00 — Overview

## Product summary

**Recipi** is a social network for home cooking — "Beli for recipes." Users save recipes from anywhere on the web with a browser extension (like Curius), keep them in a **To make** list, and when they cook one they move it to **Made**: they upload a photo, place it in their personal ranking with a few "which did you like more?" questions, and get a personal 1–10 score. Friends see each other's saves and cooks in a ranked feed, like and comment on them, and chat in real-time direct messages where they can share recipe cards.

Working name: **Recipi**. Java base package: `com.recipi`. All names in this spec use it.

## Core loop

```
Browse web → save recipe (extension shortcut) → "To make" list
           → cook it → "Mark as made" (photo + tier + 0–4 comparisons) → score 1–10
           → post appears in followers' feeds → likes, comments, DMs
```

## Users and scale

- Target: **1,000 registered users**, all public profiles, one-way follows.
- Clients: desktop web app (responsive, works on mobile browsers but not optimised for them) and a browser extension for **Chrome and Dia** (any Chromium browser that runs Chrome Web Store extensions).

## User stories

### Accounts and profiles
- US-01 As a visitor, I can sign up with email, username, display name, and password.
- US-02 As a user, I can log in and stay logged in for 30 days without re-entering my password.
- US-03 As a user, I can set a display name, a bio, and an avatar photo.
- US-04 As anyone logged in, I can view any user's profile: their ranked **Made** list with scores, their **To make** list, and their posts.
- US-05 As a user, I can search users by username prefix and follow or unfollow them.

### Saving recipes
- US-10 As a user on a recipe web page in Chrome or Dia, I can press a keyboard shortcut (default `Alt+Shift+S`), click the extension's toolbar icon, or use the right-click menu to save the recipe to my **To make** list, and I see confirmation within 1 second.
- US-11 If the page has schema.org Recipe data, the saved recipe has title, image, ingredients, steps, times, and cuisine filled in automatically.
- US-12 If the page has no recipe data, it is saved as a bookmark (title, image, link) marked "needs details", and I can fill in details by hand.
- US-13 As a user, I can create a recipe by hand in the web app (manual entry).
- US-14 As a user, I can connect the extension to my account once, and revoke that connection from settings.
- US-15 As a user, saving a recipe I've already saved tells me "Already in your list" and creates nothing new.

### Cooking and ranking
- US-20 As a user, I can mark a To-make recipe as made by uploading a required photo, an optional caption, and choosing a tier: **Loved it / It was fine / Didn't like it**.
- US-21 After choosing a tier, I answer up to 4 "which did you like more?" questions against dishes I've already made in that tier, and the recipe is inserted into my ranked list with a score from 1.0 to 10.0.
- US-22 I can skip a comparison ("Too close to call") and the recipe is placed at the best estimate so far.
- US-23 When I cook a recipe I've already made, I upload a photo and say whether it was **better / about the same / worse** than last time; its rank moves accordingly without a full re-rank.
- US-24 I can see my ranked list grouped by tier, with scores.

### Social
- US-30 As a user, my home feed shows posts ("Alex cooked Shakshuka — 8.7", "Alex saved Miso Ramen") from people I follow, ranked by recency, engagement, and how relevant they are to me.
- US-31 A new user who follows nobody still sees a feed of popular recent posts.
- US-32 I can like and unlike posts, and see who liked a post.
- US-33 I can comment on posts and reply to comments (one level of replies).
- US-34 I can delete my own posts and comments.

### Direct messages
- US-40 As a user, I can open a 1:1 conversation with someone I mutually follow.
- US-41 Messages arrive in real time without refreshing.
- US-42 I see when the other person is typing.
- US-43 I see when the other person has read my messages ("Seen").
- US-44 I can share a recipe into a conversation as a rich card (image, title, source, their score if they've made it).
- US-45 I see an unread-conversation count in the navigation.

## Non-goals (explicitly out of scope)

- Native mobile apps, PWA install, push notifications, email notifications.
- Email verification, password reset by email, OAuth/social login. (Password reset is out; document it as a known gap.)
- Private accounts, follow requests, blocking, muting, reporting, moderation tools.
- Group chats; message editing or deleting; attachments in DMs other than recipe cards.
- Server-side fetching of recipe URLs (the extension reads the page; see `01-architecture.md` D3).
- Firefox or Safari extensions.
- Embedding-based recommendations (version 2). The design leaves a clean extension point; nothing is built.
- Ingredient parsing (quantities and units), shopping lists, meal planning, nutrition.
- Admin dashboard. Internationalisation (English only).
- Horizontal scaling beyond 2 API instances.

## Decision log (summary)

Every judgment call in this spec, in one place. Details live in the section files.

| # | Decision | Reason |
|---|---|---|
| D1 | Feed uses fan-out-on-read from Postgres, plus a 60 s Redis snapshot cache | At 1k users × ~50 follows the read query is cheap; fan-out-on-write adds write amplification and cache consistency work for no measurable gain. |
| D2 | Feed scoring is a pipeline of `CandidateSource`s feeding one `FeedScorer` | Version 2 adds an `EmbeddingCandidateSource` (pgvector) without touching existing code. |
| D3 | The extension extracts JSON-LD from the live DOM; the server parses it | Avoids bot blocks and SSRF; parsing in Java keeps one tested parser and lets parsing improve without republishing the extension. |
| D4 | Extension uses a scoped, revocable `ext_` token issued via a connect page and a content-script bridge | Works in Chrome and Dia (no `chrome.identity` or `externally_connectable`), and never shares the web session. |
| D5 | Recipes are canonical and de-duplicated by normalised URL; saves are per user | Enables "who else saved this", cuisine affinity, and v2 recommendations. |
| D6 | Ranking: tier first, then binary insertion capped at 4 comparisons | Accurate placement beyond 15 items per tier; scores are interpretable bands. |
| D7 | Rankings stored as integer positions per (user, tier), shifted on insert | Lists are ≤ a few hundred items; shifting is one indexed `UPDATE`. |
| D8 | Like and comment counts are denormalised columns in Postgres, updated in the same transaction | Simpler and always consistent at this scale. **This deviates from the brief's "Redis for like counters"** — Redis is still used for feed caching, rate limits, and WebSocket relay. |
| D9 | Comments: top-level comments plus one level of replies | Covers real conversation patterns without recursive queries or deep-thread UI. |
| D10 | DMs require mutual follow at send time; 1:1 only | No spam controls needed. |
| D11 | STOMP with Spring's simple broker per instance + Redis pub/sub broadcast between instances | Uses the fixed stack (Redis) and is demonstrably correct across 2 instances. |
| D12 | Access JWT (15 min) in memory + rotating opaque refresh token in an httpOnly cookie | Standard, XSS-resistant for the long-lived credential. |
| D13 | Uploaded photos are re-encoded server-side (strips EXIF/GPS) | Cooking photos are taken at home; GPS metadata would leak home addresses. |
| D14 | Deploy everything on Railway, single API instance | One platform for Postgres, Redis, API, and web; 1k users need one instance. Two instances are demonstrated locally in load tests. |
| D15 | UUID primary keys (`gen_random_uuid()`), except messages use `bigint` identity | UUIDs prevent enumeration; message IDs need cheap monotonic ordering for read receipts. |
| D16 | Postgres image `pgvector/pgvector:pg16` from day one | v2 only needs `CREATE EXTENSION vector`. |
| D17 | Saves are public and generate low-weight `SAVED` feed posts | The user wants Curius-style public saves; low weight and per-author caps stop save sprees from flooding feeds. |
| D18 | Cook photo is required | Per the product owner. |

## Glossary

- **Recipe** — canonical record of a recipe (one per normalised URL, or one per manual entry).
- **Save / library entry** (`user_recipes`) — a user's relationship to a recipe: status `TO_MAKE` or `MADE`, plus ranking data.
- **Tier** — `LOVED`, `FINE`, or `DISLIKED`.
- **Cook log** — one instance of a user cooking a recipe, with a photo.
- **Post** — a feed item: `COOKED` (from a cook log) or `SAVED` (from a save).
- **Ranking session** — server-side state for the comparison questions while marking a recipe as made.
