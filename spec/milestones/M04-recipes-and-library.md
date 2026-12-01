# M04 — Recipes, import endpoint, and the To make list

## Goal
Recipes exist as canonical records. The import endpoint (which the extension will call in M05) parses JSON-LD and saves recipes to a user's **To make** list. Users can also add recipes by hand, view recipe pages, complete bookmark-only recipes, and manage their list in the web app.

## In scope
- Migration `V3__recipes_library_posts.sql`.
- `UrlNormalizer`, `IsoDurations`, `JsonLdRecipeParser` exactly per `04-algorithms.md` A2, with all fixtures.
- `ImportService` decision logic (A2 "Import decision"), race-safe upsert.
- Endpoints: `POST /api/saves/import` (JWT only in this milestone; extension-token auth added in M05), `POST /api/recipes`, `GET /api/recipes/{id}`, `PATCH /api/recipes/{id}` (edit rules in `08-security.md`), `GET /api/recipes/{id}/savers`, `GET /api/library?status=TO_MAKE`, `GET /api/library/lookup`, `DELETE /api/library/{entryId}` (TO_MAKE only in this milestone; MADE removal comes in M06), `GET /api/users/{username}/to-make`.
- `SAVED` post creation on new save and soft-deletion on unsave (posts aren't displayed until M07/M08, but the rows must be correct).
- Profile counts `toMake` wired.
- Rate limit rule `import`; 600 KB body limit on import.
- Web: `/library` (To make tab: grid of `RecipeCard`s with image, title, domain, saved date, remove button; "Needs details" badge on BOOKMARK_ONLY), `/recipes/new` (manual form with dynamic ingredient and step lists), `/recipes/[id]` (detail page: image, title, source link opening in new tab with `rel="noopener noreferrer"`, times, yield, cuisines, ingredients, steps, savers count, **Save** button if not saved, disabled **Mark as made** button labelled "Coming soon" — wired in M06), `/recipes/[id]/edit`.
- Profile page `/u/[username]` gets a **To make** tab.
- UI (`09-ui-ux.md`): copy `badge.tsx`, `tabs.tsx`, `ListRow.tsx`, `EmptyState.tsx` from `spec/ui/`; `RecipeCard` per §5 (grid kept, flat card); `web/src/lib/keyboard.ts` with `j`/`k` focus movement on the To make grid (§8).
- A dev-only page `/dev/import` (rendered only when `NODE_ENV !== "production"`) with a textarea to paste JSON-LD + URL and call import — used by E2E before the extension exists.

## Out of scope
Extension (M05), making/ranking (M06), feed display.

## Files to create / change
```
backend/src/main/resources/db/migration/V3__recipes_library_posts.sql
backend/src/main/java/com/recipi/recipe/{Recipe,RecipeRepository,RecipeController,RecipeService,ImportController,ImportService,JsonLdRecipeParser,ParsedRecipe,UrlNormalizer,IsoDurations,TextCleaner,RecipeEditPolicy}.java
backend/src/main/java/com/recipi/recipe/dto/*.java
backend/src/main/java/com/recipi/library/{UserRecipe,UserRecipeRepository,LibraryController,LibraryService}.java
backend/src/main/java/com/recipi/post/{Post,PostRepository,PostType}.java
backend/src/test/resources/jsonld/*.json and *.expected.json (10 fixtures from A2)
backend/src/test/java/com/recipi/recipe/{JsonLdRecipeParserTest,UrlNormalizerTest,IsoDurationsTest,ImportIT,RecipeEditAuthorizationIT,ManualRecipeIT}.java
backend/src/test/java/com/recipi/library/LibraryIT.java
web/src/app/(app)/library/page.tsx, recipes/new/page.tsx, recipes/[id]/page.tsx, recipes/[id]/edit/page.tsx, dev/import/page.tsx
web/src/features/library/*, web/src/features/recipes/*
web/src/components/{RecipeCard,RecipeForm,EmptyState,ListRow}.tsx  web/src/components/ui/{badge,tabs}.tsx  web/src/lib/keyboard.ts (+ test)
e2e/fixtures/jsonld/*.json
e2e/tests/library.spec.ts
```

## Acceptance criteria
- [ ] Every parser fixture produces its `.expected.json` exactly.
- [ ] `UrlNormalizer` cases: tracking params removed, params sorted, `www.` stripped, trailing slash removed, fragment dropped, http→https, foreign-domain canonical ignored.
- [ ] Importing the same page twice (even with different `utm_*` params) returns `alreadySaved: true` the second time and creates no new recipe, entry, or post.
- [ ] Two users importing the same URL share one `recipes` row; each has their own entry and SAVED post.
- [ ] Importing a page without Recipe JSON-LD creates a `BOOKMARK_ONLY` recipe titled from `ogTitle` (or `documentTitle`); a later import of the same URL **with** JSON-LD upgrades it to `PARSED`.
- [ ] 20 concurrent imports of the same new URL by 20 users produce exactly 1 recipe and 20 entries (no 500s).
- [ ] Payload of 601 KB → 413.
- [ ] Manual recipe creation saves it to the creator's list; editing rules enforced for all four `import_status` values (each with a negative test).
- [ ] Removing a TO_MAKE entry deletes it and soft-deletes the SAVED post; re-saving later creates a new live SAVED post.
- [ ] Web: create a manual recipe → appears in To make; open it → detail shows all fields; edit it; remove it from the list.
- [ ] Web: imported recipe text containing `<script>` or HTML entities displays as plain text.

## Tests required
- Unit: parser (10 fixtures + edge cases: empty arrays, nested `mainEntity`, numeric yield, fractional durations), `UrlNormalizerTest` (≥ 15 cases), `IsoDurationsTest`.
- Integration: `ImportIT` (all import decision branches + concurrency), `ManualRecipeIT`, `RecipeEditAuthorizationIT`, `LibraryIT`.
- E2E `library.spec.ts`: dev import page → recipe appears in To make → detail page → manual recipe flow → remove.

## Definition of done
- [ ] All acceptance criteria covered by named tests.
- [ ] Full suite green locally and in CI.
- [ ] `/dev/import` returns 404 in a production build (asserted by a web unit test on the route guard).
