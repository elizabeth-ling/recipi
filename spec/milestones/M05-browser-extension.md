# M05 — Browser extension (Chrome and Dia)

## Goal
A user installs the unpacked extension, connects it to their account once, and saves any recipe page to their To make list with `Alt+Shift+S`, the toolbar button, or the right-click menu — with clear confirmation. Works identically in Chrome and Dia.

## In scope
- Migration `V4__extension_tokens.sql`.
- Backend: extension tokens (`POST/GET/DELETE /api/extension-tokens`, `GET /api/extension/whoami`), `ExtensionTokenAuthFilter`, scope enforcement (`08-security.md`), `POST /api/saves/import`, `GET /api/library`, `GET /api/library/lookup` accept `EXT` tokens.
- Web: `/extension/connect` page (Flow 1 in `05-browser-extension.md`), **Connected extensions** section in `/settings` (list with name, prefix, created, last used; Revoke button).
- Extension: everything in `05-browser-extension.md` — manifest, background, popup states, connect bridge, extract, toast, context menu, badge, disconnect.
- E2E harness for the extension (Playwright persistent Chromium context) and static fixture recipe sites.
- `docs/manual-checks.md` with the Dia checklist and the first recorded run.

## Out of scope
Publishing to the Chrome Web Store (document steps in `extension/README.md` only). Firefox/Safari.

## Files to create / change
```
backend/src/main/resources/db/migration/V4__extension_tokens.sql
backend/src/main/java/com/recipi/exttoken/{ExtensionToken,ExtensionTokenRepository,ExtensionTokenService,ExtensionTokenController,ExtensionTokenAuthFilter,ExtensionTokenAuthentication,WhoAmIController}.java
backend/src/main/java/com/recipi/config/SecurityConfig.java (filter chain + scope rules)
backend/src/test/java/com/recipi/exttoken/{ExtensionTokenIT,ExtensionScopeAuthorizationIT}.java
web/src/app/(app)/extension/connect/page.tsx
web/src/features/settings/ConnectedExtensions.tsx
extension/src/{background.ts,popup.ts,popup.html,popup.css,connect-bridge.ts}
extension/src/lib/{api.ts,extract.ts,storage.ts,toast.ts,messages.ts,result.ts}
extension/test/{extract.test.ts,result.test.ts,connect-bridge.test.ts,payload.test.ts}
extension/test/fixtures/*.html
extension/README.md
e2e/fixtures/sites/{server.ts, recipe-jsonld.html, recipe-graph.html, no-recipe.html}
e2e/fixtures/extension.ts (Playwright fixture: launch persistent context with extension, expose extensionId and service worker)
e2e/tests/extension.spec.ts
docs/manual-checks.md
```

## Acceptance criteria
- [ ] Unpacked `dist/` loads in Chrome with no errors or warnings on `chrome://extensions`; the install permission prompt does **not** mention "all websites".
- [ ] Popup with no token shows **Connect**; clicking it opens `/extension/connect?state=…`; after **Allow** the tab shows "Connected" and the popup shows `Signed in as @<username>`.
- [ ] A `postMessage` with the wrong `state`, wrong origin, or from an iframe is ignored (unit tests).
- [ ] If the extension isn't installed, the connect page shows the install message after 3 s and revokes the token it created.
- [ ] On a fixture recipe page, the shortcut saves the recipe: in-page toast "Saved to To make", green badge, and the recipe appears in `/library` with parsed ingredients.
- [ ] Same via toolbar popup (card with image/title) and via context menu.
- [ ] Saving again shows "Already in your To make list".
- [ ] On `no-recipe.html`, the save creates a bookmark and the popup shows **Add details** linking to the edit page.
- [ ] On `chrome://extensions`, the popup shows "Recipi can't save this kind of page."
- [ ] Revoking the token in settings makes the next save show **Connect** (401 → auth cleared).
- [ ] Extension token on `GET /api/me` (or any non-extension endpoint) → 403 `INSUFFICIENT_SCOPE`.
- [ ] Creating a 6th token revokes the oldest.
- [ ] Manual Dia check recorded in `docs/manual-checks.md` with Dia version and date: connect, shortcut save, toolbar save, context-menu save all pass.

## Tests required
- Backend integration: `ExtensionTokenIT` (create/list/revoke/expiry/limit/last-used throttling), `ExtensionScopeAuthorizationIT` (every non-extension endpoint group rejects ext tokens; extension endpoints reject revoked/expired tokens).
- Extension unit: extract against fixture HTML, payload capping at 600 KB, response→result mapping, bridge validation, state check.
- E2E `extension.spec.ts`: connect flow end to end; save via service-worker-triggered command (Playwright can't press browser-level shortcuts reliably — trigger via `serviceWorker.evaluate(() => saveActiveTab("command"))` exposed on `globalThis` in test builds only) and via popup page (`chrome-extension://<id>/popup.html` opened in a tab with the fixture tab active); already-saved path; bookmark path.

## Definition of done
- [ ] All acceptance criteria covered by tests or the recorded manual check.
- [ ] Full suite green locally and in CI (E2E job builds the extension with `RECIPI_API_BASE_URL`/`RECIPI_WEB_BASE_URL` pointing at the CI stack).
- [ ] `extension/README.md` documents: build, load unpacked in Chrome and Dia, change shortcut, how to package a zip for the store.
