# 0001 — Curius-inspired visual language

Status: accepted (2026-12-01). Spec: `spec/09-ui-ux.md`, `spec/ui/`.

## Context

The product owner asked for a visual and interaction refresh: quiet, dense, mostly text, small type, a yellow highlighter accent on warm greys, built on shadcn/ui with `motion` and `lucide-react`. Product structure and flows stay as they are. The spec had no UI/UX section. Visual guidance was scattered: a Tailwind/`@theme` line in `06`, ScoreBadge colours in M06, and the system font stack in `05`.

## Decisions

| # | Decision | Reason |
|---|---|---|
| U1 | New section `spec/09-ui-ux.md` plus reference files in `spec/ui/`, copied into `web/` in M01–M06 | No web app exists yet. Writing `web/` now would get ahead of M01's scaffold and the one-branch-per-milestone process. |
| U2 | Adopt **shadcn/ui** and add `radix-ui`, `class-variance-authority`, `clsx`, `tailwind-merge`, `sonner` and `tw-animate-css` to the fixed stack | Chosen by the product owner. It provides accessible dialog, popover, menu, tooltip and toast primitives without hand-rolled focus traps. Each package has a single job and none duplicates another. |
| U3 | Tailwind v4 has no `tailwind.config`: the theme lives in `@theme` blocks in `globals.css` | Tailwind v4 is the pinned line (`06`), and the brief's "tailwind.config" maps to `@theme`. |
| U4 | Tailwind's default `text-*`, `font-weight-*`, `shadow-*`, `radius-*` and colour scales are reset to the spec's tokens | Makes the density, flatness and palette rules enforceable: an off-scale class simply doesn't exist. |
| U5 | The brief's `--accent` (yellow) keeps its name, even though shadcn uses `accent` for hover fills. Components use `bg-muted` for hover, and an ESLint rule bans `hover:/focus:bg-accent`. | The brief names the token explicitly. Renaming would confuse the design reference. |
| U6 | Dark mode follows `prefers-color-scheme` only, with no toggle | A toggle is a new settings feature and would need `next-themes` or custom code to avoid a flash. The brief asked for light and dark tokens, not a control. |
| U7 | Dark tokens the brief left out: `--border-strong #3F3D3A`, `--text-disabled #57534E`, `--highlight-strong rgb(250 204 21 / .40)`, `--destructive #F87171`, popover on `--surface`, popover shadow `.6`. Accent, accent-hover, accent-foreground and ring are the same as light. | Chosen to keep the light scale's steps. Measured contrast is in 09 §3. |
| U8 | Shell: a 220px left sidebar on ≥ 768px; a top bar plus a sheet below that | Chosen by the product owner. Replaces M02's top nav. The items are unchanged. |
| U9 | **To make** keeps its image grid, restyled flat | Chosen by the product owner. |
| U10 | ScoreBadge is neutral, not green, amber or red by tier | Green and red aren't in the palette, amber reads as the accent, and the tier colours failed AA as small text (3.2–3.3:1). The tier is still in headings, the result step and the `aria-label`. |
| U11 | Pills use secondary text, not tertiary | Tertiary on `--muted` is 4.40:1 (light) and 4.14:1 (dark), which fails AA at 11px. |
| U12 | The highlight sweep animates `background-size`, not `scaleX` | Transforms don't apply to inline boxes that wrap. Background size triggers paint only, not layout. It's the one named exception to "transform and opacity only". |
| U13 | Popovers, menus, dialogs and tooltips animate in CSS (`tw-animate-css`) with the motion values | Radix controls mounting. Driving them with motion needs `forceMount` + `AnimatePresence` plumbing in every primitive. |
| U14 | Buttons press with CSS `active:scale-98`; motion `whileTap` is used on motion elements (rows) | Works through `asChild`/`Slot` and avoids motion's button prop-type conflicts. |
| U15 | No spinners or looping animations. The extension popup's `loading` state shows static "Saving…" text, and typing is a static "typing…" line | The brief bans looping animation. |
| U16 | The inbox unread count is an inverted grey chip, not yellow | Unread isn't one of yellow's three permitted uses. |
| U17 | shadcn primitives keep kebab-case names in `components/ui/`; Recipi components stay PascalCase | Keeps `shadcn add` and diffs working. |
| U18 | The extension popup uses tokens and system fonts with Inter and Newsreader first in the stack; no bundled fonts | Bundling fonts adds size and build steps to the extension. The popup is a 360px utility surface. |

## Open items for product-owner review

1. **Focus ring contrast (all screens).** `#EAB308` is 1.92:1 against white. The inputs' 40% ring is 1.3:1. WCAG 1.4.11 wants 3:1 for focus indicators. Dark mode is fine (9:1). One possible fix is a two-tone outline: `outline: 2px solid var(--ring); box-shadow: 0 0 0 4px var(--background), 0 0 0 5px #A16207;` (`#A16207` is 4.9:1).
2. **Selected-row and active indicators.** A 2px `#FACC15` bar is 1.53:1 against white. Selection is also shown by the surface fill and medium title, but both are subtle (the surface fill is about 1.04:1).
3. **Input borders** are 1.26:1 (`--border`) against white. Fields are identified by their label and placeholder, not the border.
4. **Destructive text on `--muted`** (a highlighted "Delete" menu item, light) is 4.43:1, just under AA.
5. **Inputs at 12–13px zoom on iOS Safari** (login, signup, settings, recipe form, search, comment and message composers). The app "works on mobile browsers but isn't optimised for them". Fixing this means 16px inputs on `pointer: coarse`, which breaks the 14px cap.
6. **28px hit targets on touch** meet WCAG 2.5.8 (24px) but are small for phones.
7. **Single-key shortcuts** (`j`/`k`, `/`) fall under WCAG 2.1.4, which requires a way to turn them off unless they only work while their component has focus. `/` is global. A "Keyboard shortcuts" switch in Settings would be a new control, so it wasn't added.
8. **Recipe steps and ingredients at 13px** are long reading text at UI size. 14/22 would stay within the cap if you want them larger.
9. **ScoreBadge without tier colour** (U10). Check that feed and profile still read clearly.
10. **The feed stays photo-forward** because the cook photo is required (D18), so it's less text-led than Curius.
11. **Inter's `cv11`/`ss01` via Google Fonts.** Check in M01 that the served subset keeps these features. If not, self-host Inter with `next/font/local` (no new dependency).
