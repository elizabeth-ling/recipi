# 05 — Browser extension

## Targets

- **Chrome** (current stable) and **Dia** (The Browser Company's Chromium-based browser). Dia installs extensions from the Chrome Web Store, so one Manifest V3 build serves both.
- **Compatibility rule:** use only these APIs: `chrome.action`, `chrome.commands`, `chrome.contextMenus`, `chrome.scripting`, `chrome.storage` (`local` and `session`), `chrome.tabs`, `chrome.runtime` messaging. **Do not use** `chrome.identity`, `chrome.sidePanel`, `externally_connectable`, `chrome.offscreen`, or user-agent sniffing — they are missing or unreliable in non-Chrome Chromium browsers.
- No remote code. No `eval`. All code is bundled.

## Manifest (authoritative)

`extension/manifest.template.json` — the build replaces `__API_ORIGIN__` and `__WEB_ORIGIN__`.

```json
{
  "manifest_version": 3,
  "name": "Recipi — Save recipes",
  "short_name": "Recipi",
  "version": "0.1.0",
  "description": "Save any recipe to your Recipi 'To make' list with one shortcut.",
  "minimum_chrome_version": "120",
  "icons": { "16": "icons/16.png", "32": "icons/32.png", "48": "icons/48.png", "128": "icons/128.png" },
  "action": { "default_title": "Save to Recipi", "default_popup": "popup.html" },
  "background": { "service_worker": "background.js", "type": "module" },
  "permissions": ["activeTab", "scripting", "storage", "contextMenus"],
  "host_permissions": ["__API_ORIGIN__/*"],
  "content_scripts": [
    {
      "matches": ["__WEB_ORIGIN__/extension/connect*"],
      "js": ["connect-bridge.js"],
      "run_at": "document_idle"
    }
  ],
  "commands": {
    "save-recipe": {
      "suggested_key": { "default": "Alt+Shift+S", "mac": "Alt+Shift+S" },
      "description": "Save this recipe to Recipi"
    }
  }
}
```

Why these permissions: `activeTab` grants temporary access to the current tab only when the user invokes the extension (shortcut, toolbar, context menu), so we never need `<all_urls>`. `host_permissions` covers only our API. This keeps the install prompt free of "read and change all your data on all websites".

## Files

```
extension/
  manifest.template.json
  build.mjs                 # esbuild: bundles entries, writes dist/manifest.json, copies static files
  src/
    background.ts           # service worker: commands, context menu, message router, save flow
    popup.ts, popup.html, popup.css
    connect-bridge.ts       # content script on WEB_ORIGIN/extension/connect
    lib/
      api.ts                # fetch wrapper: base URL, Authorization, error mapping
      extract.ts            # extractPage() — injected into the page; must be self-contained
      storage.ts            # typed get/set for chrome.storage
      toast.ts              # showToast() — injected into the page; self-contained, Shadow DOM
      messages.ts           # message type definitions
  test/                     # Vitest unit tests (jsdom)
  icons/
  dist/                     # build output (git-ignored); load unpacked from here
```

Build-time constants (esbuild `define`): `__API_BASE__`, `__WEB_BASE__` from env `RECIPI_API_BASE_URL` / `RECIPI_WEB_BASE_URL` (defaults `http://localhost:8080` / `http://localhost:3000`).

## Storage

| Key | Area | Value |
|---|---|---|
| `auth` | `local` | `{ token: "ext_…", user: UserSummary, expiresAt }` |
| `connectState` | `session` | random 32-byte base64url string, set when the connect tab opens, cleared after use |

## Flow 1 — Connect account

1. Popup shows **"Connect your Recipi account"** when `auth` is missing or `whoami` returns 401.
2. Click → background generates `state`, stores it in `storage.session`, opens tab `${WEB}/extension/connect?state=${state}`.
3. Web page `/extension/connect` (requires login; redirects to `/login?next=…` otherwise) shows "Allow the Recipi extension to save recipes to your account?" with a device-name input defaulting to `"<Browser> on <OS>"` (derive from `navigator.userAgentData` if present, else `"Browser extension"`).
4. On **Allow**: page calls `POST /api/extension-tokens {name}`, then `window.postMessage({ type: "RECIPI_EXTENSION_TOKEN", state, token, user, expiresAt }, window.location.origin)`, then shows "Connected — you can close this tab."
5. `connect-bridge.ts` listens for `message` events where `event.source === window`, `event.origin === WEB_ORIGIN`, and `data.type === "RECIPI_EXTENSION_TOKEN"`; forwards `{state, token, user, expiresAt}` to the background with `chrome.runtime.sendMessage`.
6. Background compares `state` with `storage.session.connectState` (constant-time compare); on match stores `auth`, clears `connectState`, replies `{ok:true}`. The bridge then posts `{type:"RECIPI_EXTENSION_CONNECTED"}` back to the page so it can show success. Mismatch → ignore and log.
7. If the page doesn't receive `RECIPI_EXTENSION_CONNECTED` within 3 s (extension not installed), it shows "We couldn't find the extension. Install it, then try again." and revokes the token it just created (`DELETE /api/extension-tokens/{id}`).

## Flow 2 — Save the current page

Triggered by: command `save-recipe`, popup open (auto-runs), or context menu item `Save to Recipi` (registered on install with `contexts: ["page"]`; saving linked pages is out of scope).

```
async function saveActiveTab(trigger):
    tab = active tab in current window
    if no auth:
        if trigger == popup → return {kind: "needsConnect"}
        else → set badge "!" (red), inject toast "Connect Recipi first — click the Recipi icon" (ignore failures), return
    if tab.url is not http(s): → result {kind: "unsupported"}        # chrome://, dia://, Web Store, file://, PDF viewer
    try:
        [{result: page}] = await chrome.scripting.executeScript({ target: {tabId}, func: extractPage })
    catch:  → result {kind: "unsupported"}                            # restricted pages throw
    response = POST /api/saves/import { ...page, source: "EXTENSION" } with 8 s timeout
    map response → result:
        201                → {kind: "saved", entry, recipe}
        200                → {kind: "already", entry, recipe}
        401                → clear auth; {kind: "needsConnect"}
        429                → {kind: "error", message: "Slow down a little — try again in a minute."}
        network / 5xx      → {kind: "error", message: "Couldn't reach Recipi. Try again."}
    if trigger != popup: inject showToast(result) into tab (ignore failures); set badge "✓" (green) for 2 s or "!" (red)
    return result
```

`extractPage()` (runs in the page; must not reference imports or closures):
```ts
() => {
  const blocks = Array.from(document.querySelectorAll('script[type="application/ld+json"]'))
    .slice(0, 20)
    .map(s => (s.textContent ?? "").slice(0, 200_000));
  const meta = (sel: string) => document.querySelector<HTMLMetaElement>(sel)?.content ?? null;
  return {
    pageUrl: location.href,
    canonicalUrl: document.querySelector<HTMLLinkElement>('link[rel="canonical"]')?.href ?? null,
    documentTitle: document.title.slice(0, 500),
    ogTitle: meta('meta[property="og:title"]')?.slice(0, 500) ?? null,
    ogImage: meta('meta[property="og:image"]')?.slice(0, 2048) ?? null,
    jsonLd: blocks,
  };
}
```

Total payload is capped at 600 KB by the background before sending (drop trailing blocks until it fits).

## Popup UI states

| State | Content |
|---|---|
| `loading` | "Saving…" (static text, no spinner — `09-ui-ux.md` §7) |
| `needsConnect` | Logo, one line of copy, **Connect your Recipi account** button |
| `saved` | Recipe image (if any), title, source domain, "Saved to To make ✓", link **Open in Recipi** (`${WEB}/recipes/{id}`), and if `importStatus == BOOKMARK_ONLY`: "We couldn't read this recipe's details — **Add details**" (`${WEB}/recipes/{id}/edit`) |
| `already` | Same card, "Already in your To make list" (or "You've made this — 8.7" when status MADE) |
| `unsupported` | "Recipi can't save this kind of page." |
| `error` | Message + **Try again** |
| footer (all connected states) | "Signed in as @alex · Disconnect" and the current shortcut (from `chrome.commands.getAll()`), with "Change" linking to the shortcuts page (`chrome://extensions/shortcuts`; in Dia the same page is reachable from its extensions menu — show the text, since extensions can't open `chrome://` URLs in every browser) |

Popup size 360 × auto (max 520 px). Plain TypeScript + DOM, no framework. Styles in `popup.css`: the colour tokens, type sizes and radius from `09-ui-ux.md`, light and dark via `prefers-color-scheme`, no bundled web fonts (`09-ui-ux.md` §9). **Connect your Recipi account** is the only yellow (primary) button.

**Disconnect** clears `auth` and calls `DELETE /api/extension-tokens/{id}` (best effort; the id is stored with auth).

## In-page toast

`showToast(result)` is injected with `chrome.scripting.executeScript({ func: showToast, args: [result] })`. It creates `<div id="recipi-toast-host">` with a closed Shadow DOM (so page CSS can't affect it), fixed bottom-right, 280 px wide, styled as a popover surface (`09-ui-ux.md` §9; colours inlined in the shadow root since page CSS variables don't reach it), `z-index: 2147483647`, auto-dismiss after 3 s, click to dismiss, replaces an existing toast. Text only from the result (escaped via `textContent`; never `innerHTML`).

## Shortcut notes

- `Alt+Shift+S` is a suggestion; Chrome doesn't assign it if it conflicts. Users can change it at the browser's extension shortcuts page.
- Commands only fire while the browser window is focused. True system-wide shortcuts aren't possible for page-dependent actions (documented, not a bug).

## Tests

- **Unit (Vitest + jsdom):** `extractPage` against fixture HTML (with/without JSON-LD, canonical, og tags, > 20 blocks, giant blocks); payload capping; response → result mapping (all status codes); `connect-bridge` rejects wrong origin, wrong `source`, wrong `type`; background rejects state mismatch.
- **E2E (Playwright, Chromium with `--load-extension`):** see M05. Playwright launches a persistent context with `--disable-extensions-except=<dist> --load-extension=<dist>`; fixture recipe pages are served by a tiny static server in `e2e/fixtures/sites/`.
- **Manual Dia check (each release):** load unpacked `dist/` in Dia → connect → save a fixture page via shortcut, toolbar, and context menu → confirm toast and web app list. Record the result in `docs/manual-checks.md` with date and Dia version.
