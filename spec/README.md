# Recipi — specification

A social network for home cooking: save recipes from anywhere with a Chrome/Dia extension, rank what you cook with pairwise comparisons, and share with friends through a ranked feed, comments, and real-time DMs.

## How to use this spec with a coding agent

1. Put `AGENTS.md`, `CLAUDE.md`, `scripts/`, and this `spec/` folder at the root of an empty repository and commit them.
2. Run **one milestone at a time**, in order, as an agent loop: `scripts/milestone-loop.sh M01`. Or open Claude Code in auto mode and paste `scripts/loop-prompts/build.md` with the placeholders filled in.
3. Review the PR against the milestone's acceptance checkboxes before starting the next one.

Every milestone works end to end on its own; later milestones only add to earlier ones.

## Sections

| File | Contents |
|---|---|
| [`00-overview.md`](00-overview.md) | Product summary, user stories, non-goals, decision log, glossary |
| [`01-architecture.md`](01-architecture.md) | Components, Mermaid diagrams, request flows, key decisions (feed fan-out, extension import, real-time), config |
| [`02-data-model.md`](02-data-model.md) | Every table as Flyway SQL migrations V1–V8, ER diagram |
| [`03-api-contract.md`](03-api-contract.md) | Every REST endpoint and WebSocket destination with JSON examples and error codes |
| [`04-algorithms.md`](04-algorithms.md) | Pairwise ranking, JSON-LD import and URL normalisation, feed scoring — pseudocode and constants |
| [`05-browser-extension.md`](05-browser-extension.md) | Manifest, connect flow, save flow, popup states, Chrome + Dia compatibility |
| [`06-repository-layout.md`](06-repository-layout.md) | Folder structure, routes, naming conventions, coding standards |
| [`07-performance-observability.md`](07-performance-observability.md) | Targets, seed data, k6 scenarios, metrics, logging |
| [`08-security.md`](08-security.md) | Auth flow, authorisation matrix, validation, rate limits, uploads, CSP |
| [`09-ui-ux.md`](09-ui-ux.md) | Visual and interaction language: type, colour tokens, layout and app shell, components, icons, motion, keyboard shortcuts. Reference files in [`ui/`](ui/README.md) |

## Milestones

| # | Milestone | Adds |
|---|---|---|
| [M01](milestones/M01-skeleton.md) | Skeleton | Monorepo, Docker Compose, health check, CI, one test per app |
| [M02](milestones/M02-auth-and-profiles.md) | Auth and profiles | Signup/login, JWT + refresh rotation, rate limiting, basic profile |
| [M03](milestones/M03-media-and-avatars.md) | Media and avatars | Presigned uploads, server re-encode (EXIF strip), avatars |
| [M04](milestones/M04-recipes-and-library.md) | Recipes and library | JSON-LD parser, import endpoint, manual recipes, To make list |
| [M05](milestones/M05-browser-extension.md) | Browser extension | Connect flow, shortcut/toolbar/context-menu save, Chrome + Dia |
| [M06](milestones/M06-mark-as-made-and-ranking.md) | Mark as made and ranking | Photo + tier + binary-insertion comparisons, scores, re-cooks |
| [M07](milestones/M07-follows-and-profiles.md) | Follows and profiles | Follow graph, full public profiles, user search |
| [M08](milestones/M08-feed-v1.md) | Feed v1 | Candidate sources, scoring, diversity, snapshot pagination |
| [M09](milestones/M09-likes-and-comments.md) | Likes and comments | Likes, one-level threaded comments, engagement in ranking |
| [M10](milestones/M10-direct-messages.md) | Direct messages | STOMP over WebSocket, persistence, Redis cross-instance relay |
| [M11](milestones/M11-dm-realtime-extras.md) | DM extras | Typing, read receipts, recipe cards, unread counts |
| [M12](milestones/M12-load-testing-and-deploy.md) | Load testing and deploy | Seeder, k6, Grafana, results write-up, Railway deploy |

## Resume-ready outputs (produced in M12)

- p95 feed latency (cached and uncached) at 50 req/s on 1,000 seeded users.
- 1,000 concurrent WebSocket connections across 2 instances; p95/p99 message delivery latency, same-instance vs cross-instance.
- Throughput and error rates for likes, comments, and recipe imports.
- Before/after numbers for any bottleneck found and fixed.
