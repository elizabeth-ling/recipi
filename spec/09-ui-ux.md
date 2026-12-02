# 09 — UI and UX

The visual and interaction language for the web app (and, where noted, the extension popup). It is quiet and dense: mostly text, plenty of whitespace, small type, and a yellow highlighter accent on warm greys. This section changes how things look and feel. Screens, routes, flows and copy stay as the milestone files define them.

**Reference implementation:** `spec/ui/` holds the tokens, font setup, motion presets and shadcn/ui component overrides. M01 and M02 copy them into `web/` (see `spec/ui/README.md` for the copy map). If this document and those files disagree, fix both in the same commit.

## 1. Principles

- **Content first.** The UI steps back so recipe titles, captions, comments and messages carry the page.
- **Dense but calm.** Type is small and components are tight, with generous whitespace around them.
- **Yellow means attention.** Use it only for a highlight, the active or selected state, and the single primary action on a screen. Never use it for large backgrounds, status, or decoration.
- **Flat surfaces.** Use 1px borders and very light fills, never elevation. Only floating layers (popovers, dropdowns, dialogs, tooltips, toasts, the floating **New posts** button) get a shadow.
- **Motion is felt, not seen.** Keep it short and subtle, and only use it to explain a change of state.

## 2. Typography

| Family | Font | Use | Weights |
|---|---|---|---|
| Serif | **Newsreader** (fallback Source Serif 4, Georgia, serif), optical size axis on | Page titles, section headings, dialog titles, empty-state headlines, recipe and row titles, excerpts and quotes, the ranking result score | 400–500. Never bold. Italic allowed for emphasis. |
| Sans | **Inter**, `font-feature-settings: "cv11", "ss01"` | Everything else | 400 and 500 only |

Newsreader loads through `next/font/google` and Inter through `next/font/local` from `web/src/fonts/` (the Google subset drops `cv11`/`ss01`; ADR 0002); both are self-hosted at build time and are exposed as `--font-serif` and `--font-sans` (`spec/ui/fonts.ts`, `globals.css`). The theme defines only `font-normal` (400) and `font-medium` (500); "bold" anywhere in a milestone file means `font-medium`.

| Token (Tailwind class) | Font | Size / line height | Use |
|---|---|---|---|
| `text-display` | serif | 28 / 34, tracking −0.01em | Page title, one per page; ranking result score |
| `text-title` | serif | 20 / 26 | Section headings, dialog titles, empty-state headlines, comparison prompt |
| `text-subtitle` | serif | 16 / 22 | Card and row titles, excerpts, tier picker options |
| `text-body` | Inter | 13 / 20 | Default: comments, messages, bios, ingredients, steps |
| `text-small` | Inter | 12 / 18 | Meta lines, secondary text, buttons, inputs, menu items |
| `text-caption` | Inter | 11 / 16, tracking 0.01em | Timestamps, counts, labels, badges |

Rules:
- Body size is 13px. No UI text is larger than 14px; only the three serif tokens go above it.
- Tailwind's default `text-xs … text-9xl` scale is removed, so only the six tokens exist.
- Counts, scores, dates and ranks use `tabular-nums`.
- Uppercase only for 11px labels, with 0.04em tracking (`label-caps` utility).
- Running text has a maximum width of about 68ch (`max-w-prose`): recipe steps, bios, captions, long comments.

## 3. Color

Warm greys with a yellow accent. Tokens are CSS variables in `globals.css`. Dark mode follows the OS (`prefers-color-scheme`) and there is no in-app toggle (`docs/decisions/0001-curius-visual-language.md`).

| Token | Light | Dark | Tailwind | Use |
|---|---|---|---|---|
| `--background` | `#FFFFFF` | `#141413` | `bg-background` | Page |
| `--surface` | `#FAFAF9` | `#1C1B1A` | `bg-surface` | Row hover and selection, disabled inputs, dark-mode popovers |
| `--muted` | `#F5F5F4` | `#262524` | `bg-muted` | Pills, ghost hover, menu item highlight |
| `--border` | `#E7E5E4` | `#2E2D2B` | `border-border` | Dividers, inputs, cards |
| `--border-strong` | `#D6D3D1` | `#3F3D3A`¹ | `border-border-strong` | Hover borders, link underlines |
| `--foreground` | `#1C1917` | `#F5F5F4` | `text-foreground` | Body text |
| `--text-secondary` | `#57534E` | `#A8A29E` | `text-fg-secondary` | Secondary text, pill text |
| `--text-tertiary` | `#78716C` | `#8A847E` | `text-fg-tertiary` | Meta, timestamps, placeholders, idle icons |
| `--text-disabled` | `#A8A29E` | `#57534E`¹ | `text-fg-disabled` | Disabled or decorative only (fails contrast for text) |
| `--accent` | `#FACC15` | `#FACC15` | `bg-accent` | Primary button fill, active indicator, active pill |
| `--accent-hover` | `#EAB308` | `#EAB308`¹ | `bg-accent-hover` | Primary hover |
| `--accent-foreground` | `#1C1917` | `#1C1917`¹ | `text-accent-foreground` | Text on yellow. Always dark, never white. |
| `--highlight` | `rgb(253 224 71 / .45)` | `rgb(250 204 21 / .22)` | `highlight` utility | Text highlight |
| `--highlight-strong` | `rgb(250 204 21 / .65)` | `rgb(250 204 21 / .40)`¹ | | Hovered or selected highlight, `::selection` |
| `--ring` | `#EAB308` | `#EAB308`¹ | `ring-ring`, focus outline | Focus |
| `--destructive` | `#DC2626` | `#F87171`¹ | `text-destructive` | Rare. Text only where possible. |

¹ Not given in the design brief, so chosen to match the scale. Recorded in ADR 0001.

**How the tokens map to shadcn/ui slots.** `primary` → `--accent`, `primary-foreground` → `--accent-foreground`, `secondary`/`card` → `--background`, `popover` → `--background` (light) or `--surface` (dark), `muted-foreground` → `--text-tertiary`, `input` → `--border`. **shadcn's own `accent` slot (its hover fill) collides with our yellow `--accent`.** Components must use `bg-muted` for hover, focus and highlighted fills, never `bg-accent`. See §5 "After `shadcn add`".

Rules:
- All text meets WCAG AA (4.5:1) at its size. Measured contrast:

  | Text | on background | on surface | on muted |
  |---|---|---|---|
  | foreground (L / D) | 17.5 / 16.9 | 16.7 / 15.8 | 16.0 / 14.0 |
  | secondary (L / D) | 7.6 / 7.3 | 7.3 / 6.8 | 7.0 / 6.1 |
  | tertiary (L / D) | 4.8 / 5.0 | 4.6 / 4.7 | **4.4 / 4.1 ✗** |
  | destructive (L / D) | 4.8 / 6.7 | 4.6 / 6.2 | **4.4 ✗** / 5.5 |
  | accent-foreground on accent | 11.4 | | |

  **Never put tertiary text on `--muted`.** Pills and anything else on `--muted` use secondary text.
- Links in running text use the `link` utility: foreground text, a 1px `--border-strong` underline offset by 3px, and an `--accent` underline on hover. Navigational text (nav items, row titles, card titles) is not underlined.
- `::selection` uses `--highlight-strong`.
- No other hues. Tier, status and success are shown with text, never colour (see ScoreBadge, §5).

## 4. Spacing, radius, layout

- **Grid:** 4px base (Tailwind's default spacing). The usual steps are 4, 8, 12, 16, 24, 32 and 48 (`1, 2, 3, 4, 6, 8, 12`).
- **Radius:** `rounded-xs` 2px (highlights), `rounded-md` 6px (inputs, buttons, menu items, thumbnails), `rounded-lg` 8px (cards, popovers, dialogs, photos), `rounded-full` (pills, avatars, badges).
- **Heights:** list rows are 32–36px for one line (`min-h-9`) and grow for a meta line. Buttons and inputs are 28px (`sm`) or 32px (default). Menu items are 28px.
- **Dividers:** a 1px `--border` divider (`divide-y`) is preferred to a boxed card. Lists, the feed, comments, the inbox and settings sections all use dividers. The **To make** image grid keeps bordered cards.
- **Shadow:** only `shadow-popover` (`0 8px 24px -12px rgb(0 0 0 / .15)`; `.6` in dark mode) on floating layers. Tailwind's default shadow scale is removed.

### App shell

| Viewport | Shell |
|---|---|
| ≥ 768px (`md`) | A fixed **220px left sidebar** (`w-sidebar`, `border-r`, `bg-background`, full height). From top to bottom: the wordmark "Recipi" (serif 16), user search (M07), nav items **Feed · Library · Messages** (32px rows, 16px icons, Messages gets the unread count in M11), and the avatar menu pinned to the bottom (avatar 24px + display name; dropdown: Profile, Settings, Log out). The content area to the right holds a centered column. |
| < 768px | A 44px top bar (wordmark plus a menu icon button), with the sidebar content in a left sheet (Dialog, 260px, slides in from the left, opacity + `x`). Search is inside the sheet. |

The active nav item has foreground text and a 2px yellow left indicator (shared `layoutId`) that slides between items. Idle items have secondary text and tertiary icons.

Auth pages (`/login`, `/signup`) and `/extension/connect` have no sidebar: a centered 320px column with a `text-display` title.

### Content column

The column is centered with 48px top padding and 24px horizontal padding. Widths:

| Width | Pages |
|---|---|
| 640px (`max-w-content-narrow`) | Feed, post + comments, cook flow steps 1, 2 and 4, settings, followers/following, extension connect |
| 720px (`max-w-content`) | Library, profile, recipe detail and edit, manual entry, comparison step, inbox, conversation |

Each page has exactly one `text-display` title, except the feed, where the sidebar identifies the page and the column starts with the list.

## 5. Components

Built on **shadcn/ui** primitives (Radix, via the `radix-ui` package), restyled through tokens and variant classes rather than forked behaviour. shadcn primitives live in `web/src/components/ui/` with shadcn's kebab-case file names, so `shadcn add` and diffs still work. Recipi components stay `PascalCase.tsx` in `web/src/components/`.

### Primitives (`spec/ui/components/ui/`)

**Button** (`button.tsx`)
- Variants: `primary` (yellow fill, dark text), `secondary` (white with a 1px border; border-strong and a surface fill on hover; the default), `ghost` (no border, muted fill on hover), `link` (the `link` utility, with its hit target padded to 28px), plus a rarely used text-only `destructive`.
- Sizes: `sm` 28px, `default` 32px, `icon` 32px, `icon-sm` 28px.
- Text is 12px, weight 500. The icon and label sit 6px apart (`gap-1.5`). Icons are 14px.
- Press: `active:scale-98`, 120ms. No hover scale. Hover fills change instantly, with no colour transition.
- **At most one primary button per view.** Lists of Follow buttons use `secondary`, and only the profile header's Follow is `primary`.
- Icon-only buttons need an `aria-label` and a `<Tooltip>` with the same text.

**Input and Textarea** (`input.tsx`, `textarea.tsx`)
- Text is 12px (inputs) or 13px (textareas: comments, captions, messages, bios), with a 1px border and `--text-tertiary` placeholders.
- Focus: the border becomes `--ring`, plus a 2px `--ring` ring at 40%. This replaces the global offset outline.
- Invalid: a destructive border, with the error below in `text-small text-destructive`.
- Labels are `text-small font-medium` above the field, with 4px between label and field.

**Tag / pill** (`badge.tsx`)
- 11px, 20px tall, `rounded-full`.
- `default` is a `--muted` fill with **secondary** text. Secondary, because tertiary fails on muted (§3).
- `active` is a yellow fill with dark text. `outline` is a 1px border.
- Used for cuisines, **Needs details**, the dev "why?" chip, and the selected filter state.

**Popover / Dropdown menu** (`popover.tsx`, `dropdown-menu.tsx`)
- 8px radius, a 1px border, `bg-popover` and `shadow-popover`.
- Menu items are 12px, 28px tall, with a `--muted` highlight. Destructive items use destructive text.
- Enter: opacity + scale 0.98 → 1 from the trigger (Radix transform origin), 180ms. Exit: opacity, 120ms.

**Dialog** (`dialog.tsx`)
- Same surface as Popover, max 448px wide, positioned 20% from the top, with an overlay of `foreground/10`.
- Title is serif 20 and the description is 13px secondary. The close button is an icon button (14px X).
- Used for likers, savers and share recipe, and as the mobile nav sheet.

**Tooltip** (`tooltip.tsx`)
- An inverted chip: foreground fill, background text, 11px, 400ms delay.

**Tabs** (`tabs.tsx`)
- 36px tall with a bottom border. Labels are 12px medium, tertiary when idle and foreground when active, with an optional caption count.
- The active tab has a 2px yellow underline (shared `layoutId`) that slides between tabs.
- Used by the Library (To make · Made) and profile (Ranked · To make · Posts) tabs.

**Toasts** (`sonner.tsx`)
- Small (12px), bottom-center, neutral (popover surface), at most 3 visible.
- An action button is yellow only when it is an **Undo**. Any other action ("Open") is a `link`.
- Error toasts use destructive title text.

### Recipi components

**ListRow** (`spec/ui/components/ListRow.tsx`)
- A serif 16px title and a sans meta line (12px, tertiary, ` · `-separated, e.g. domain · time · count). The whole row is a link, and trailing controls sit above it.
- Hover gives a `--surface` fill. Selected (keyboard or route) gives a `--surface` fill, a medium-weight title and a 2px yellow left indicator (shared `layoutId`).
- Rows press to 0.98 and stagger in on mount (§7).
- Used for: Made list rows (rank number + 32px thumbnail + title + ScoreBadge + "made N×"), followers/following, search results, SAVED posts, inbox rows (unread → medium title and secondary meta), connected extensions, likers and savers.

**Highlight and Quote** (`spec/ui/components/Highlight.tsx`)
- An inline `--highlight` background with `0 2px` padding and a 2px radius. `box-decoration-break: clone` keeps it clean across line breaks. It turns `--highlight-strong` when hovered or selected.
- `sweep` plays the signature sweep once (§7).
- `Quote` is serif 16 with the highlight.
- Highlights appear only for: the matched prefix in user search results (M07), the score and rank line on the ranking result step (M06, with sweep), and a shared-recipe note in a RecipeCard message (M11). Cook captions are serif 16 *without* a highlight, so the feed doesn't turn yellow.

**EmptyState** (`spec/ui/components/EmptyState.tsx`)
- A serif 20 headline, one line of 13px secondary text, and at most one action. Left-aligned in the column.

**RecipeCard** (To make tab grid, M04)
- The grid layout is kept: 3 columns at 720px and 2 below 640px, with a 16px gap.
- The card is flat, with a 1px border, 8px radius and no shadow. Hover changes the border to `--border-strong` (no lift or scale).
- Contents: a 4:3 image (or a `--muted` placeholder with a 16px tertiary icon), then a 12px padded body with a serif 16 title (2-line clamp), a meta line (domain · saved date) and **Needs details** as a default pill.
- **Remove** is an `icon-sm` ghost button with a tooltip, top-right, visible on hover or focus within the card.

**PostCard** (M07/M08). The feed is a divided list, not boxed cards.
- *COOKED:* author row (20px avatar, name 12 medium, ` · ` relative time in tertiary caption), then the photo (full column width, 4:3, 8px radius), then the recipe title (serif 16 link), then ScoreBadge, then the caption (serif 16, max 68ch), then the action row (like, comment count, send).
- *SAVED:* a single ListRow-style line: "**Alex** saved *Miso Ramen*", with a 32px thumbnail and a meta line.
- The 16px vertical padding between posts comes from the dividers.

**ScoreBadge** (M06)
- Neutral: a 20px tall `rounded-md`, 1px border, `text-small font-medium tabular-nums` foreground, one decimal.
- The tier is not colour-coded. It comes from context (tier section headings, the result step's tier label) and from `aria-label="8.7, loved it"`.

**Ranking flow** (`/cook/[entryId]`, M06). Steps and behaviour are unchanged.
- *Photo:* the ImageUpload dropzone is a 1px dashed `--border-strong` outline, 8px radius, on `--surface`. While dragging over it, the border becomes `--accent`. Progress is a 2px bar with a `--muted` track and a foreground fill, animated with `scaleX`.
- *Tier/verdict picker:* the three options stay large. They are stacked full-width secondary buttons, 48px tall, with serif 16 labels. Clicking one advances, as before. They are choices, not primary actions.
- *Comparison:* two card buttons side by side (each half of 720px; 1px border, 8px radius, 4:3 image, serif 16 title, caption meta: "Your photo" or the current score). Hover shows border-strong and focus shows the ring. Above them is the prompt "Which did you like more?" in `text-title`. **Too close to call** is a ghost button. Below is a caption hint: "← / → to choose · S to skip". Progress dots are 6px: done ones are foreground, the current one is accent, and the rest are border-strong.
- *Result:* the score is `text-display` serif tabular inside a Highlight with `sweep`. The tier label is `text-small` secondary, and "#3 of 12 in Loved" is body secondary. **View my rankings** is primary and **Back to library** is secondary.

**Made tab and profile Ranked tab** (M06): three tier sections, each with a `text-title` heading ("Loved it", "It was fine", "Didn't like it") and a caption count, followed by a divided list of ListRows.

**Engagement** (M09)
- *Like:* an `icon-sm` ghost heart (14px) plus a caption count. When liked: `fill-accent` with a foreground stroke and `aria-pressed="true"`. The optimistic toggle is unchanged.
- *Comments:* a divided list. Author line 12 medium + caption time, body 13. Replies are indented 24px with a 1px left border. "Comment deleted" is italic tertiary.
- *Composer:* a textarea with a caption counter (tabular, destructive at the limit) and **Post** as the page's one primary button.

**Messages** (M10/M11)
- *Bubbles:* 13px, max 75% width, 8px radius. Your messages have a `--muted` fill; theirs have a 1px border on the background.
- *Status:* "Sending…" is a tertiary caption. "Not sent — Retry" is a destructive caption with a link button. "Seen" is a tertiary caption under your last read message.
- *Typing:* "typing…" is a tertiary italic caption in the header. It fades in and out and **never loops** (no animated dots).
- *RecipeCard message:* bordered, 8px radius, with a 48px thumbnail, a serif 16 title, the domain and a ScoreBadge. The note sits above it as a Quote.
- *Unread count in the nav:* an inverted chip (`bg-foreground text-background`, caption, tabular, 16px tall), not yellow, because unread isn't one of yellow's three uses.

**Avatar**
- `rounded-full`, sized 20 (inline meta), 24 (nav), 32 (rows), 56 (profile header).
- The initials fallback is a `--muted` fill with secondary 11px medium text.

**Profile header** (M07)
- A 56px avatar and the display name in `text-display`, then @username as small tertiary text, then the bio as body secondary (68ch), then counts as caption tabular links.
- **Follow** is primary and **Following** is secondary. **Message** is secondary.

**Settings**
- Sections are separated by dividers, each with a `text-title` heading.
- Connected extensions are ListRows with **Revoke** as a destructive text button.

**Forms** (auth, settings, manual recipe entry and edit)
- Inputs are default size, stacked 16px apart.
- One primary submit per form; Cancel is secondary or ghost.
- Dynamic ingredient and step lists use `icon-sm` ghost add and remove buttons with tooltips.

### After `shadcn add`

Any newly added shadcn component must be adjusted before it's committed:
1. Replace `bg-accent`/`text-accent-foreground` hover, focus and highlight fills with `bg-muted`/`text-foreground`.
2. Replace `shadow-xs`, `shadow-sm`, `shadow-md` and `shadow-lg` with nothing, or with `shadow-popover` on floating layers. (Those utilities no longer exist, so they're harmless but misleading.)
3. Replace `text-xs`, `text-sm` and `text-base` with `text-small`/`text-body`, and `font-semibold` with `font-medium`.
4. Replace animation timings with `duration-180 ease-standard` (enter) and `duration-120` (exit), and `zoom-in-95` with `zoom-in-98`.
5. Replace `focus-visible:ring-[3px]` with nothing, so the global focus outline applies (inputs excepted).

ESLint enforces the worst case. `web/eslint.config.mjs` adds `no-restricted-syntax` for string literals and template elements matching `/\b(hover|focus|data-\[highlighted\]|data-highlighted):bg-accent(?![\w-])/` (a trailing `\b` would also flag the primary button's `hover:bg-accent-hover`), with the message "bg-accent is yellow; use bg-muted for hover/focus fills".

## 6. Icons

- `lucide-react` only. No other icon sets, inline SVG icons or emoji as icons.
- Size: 14px inline and in buttons, 16px in navigation, always `strokeWidth={1.5}`.
- Colour: `--text-tertiary` by default and `--foreground` on hover or when active. On a primary button, icons use `--accent-foreground`.
- Icon-only buttons need an `aria-label` and a tooltip. Decorative icons next to a text label get `aria-hidden`.

## 7. Motion

The library is `motion` (Framer Motion), always imported from `motion/react`. Shared presets are in `spec/ui/motion.ts` → `web/src/lib/motion.ts`.

- The app is wrapped in `<MotionConfig reducedMotion="user" transition={{ duration: 0.18, ease: [0.22, 1, 0.36, 1] }}>` (`spec/ui/providers.tsx`).
- **Durations:** 120ms micro (hover, press, exit), 180ms standard (enter), 240ms layout. Nothing over 300ms.
- **Springs** (layout and shared elements): `{ type: "spring", stiffness: 500, damping: 40 }`.
- **Only `transform` and `opacity` animate** (plus `layout`). The one named exception is the highlight sweep, which animates `background-size`: transforms don't apply to inline text that wraps, and `background-size` only triggers paint, not layout. Colour changes on hover are instant.

| Pattern | Spec | Where |
|---|---|---|
| Enter | `opacity 0 → 1`, `y 4 → 0`, 180ms (`fadeRise`) | Page content, cook-flow steps, new messages, new comments |
| List stagger | 25ms per item, items after the 8th enter together (`list`, `listItem`) | Feed page 1, library, Made list, inbox, followers. Only on first mount: infinite-scroll pages and live messages don't stagger. |
| Exit | opacity only, 120ms, inside `AnimatePresence` | Removed rows, deleted comments, dismissed steps |
| Press | `whileTap={{ scale: 0.98 }}` on motion rows; `active:scale-98` on buttons and cards | Buttons, rows, comparison cards, grid cards. No hover scale. |
| Active indicator | A shared `layoutId` element, spring | Sidebar nav, tabs, selected row, progress dot |
| Highlight sweep | `--highlight` grows from 0 to 100% width from the left, 220ms, `ease-standard` (`highlight-sweep`) | Result score, search match on first appearance |
| Popovers, menus, dialogs, tooltips | `opacity` + `scale 0.98 → 1` from the trigger, 180ms in, 120ms out | All floating layers. Done in CSS with `tw-animate-css` because Radix owns mounting; the values match `motion.ts`. |
| Height changes | `layout` prop, never hand-animated `height: auto` | "View N more replies", expanding ingredient lists, typing line |
| Score reveal | `scoreReveal`: opacity + scale 0.98 → 1, then the sweep | Ranking result step |
| Mobile nav sheet | opacity + `x: -8 → 0`, 180ms | < 768px |

Never use bounce, parallax, page-wide route transitions, looping animations (including spinners: a busy button shows "Saving…" text and `aria-busy`), or skeleton shimmer. Loading placeholders are static `--muted` blocks.

**Reduced motion:** everything still works. `MotionConfig reducedMotion="user"` drops transforms and keeps opacity fades. `globals.css` neutralises the `tw-animate-css` scale and translate, the press scale, and the sweep, which shows the highlight at once.

## 8. Interaction and accessibility

- **Focus:** every interactive element shows a visible focus state. The global `:focus-visible` style is a 2px `--ring` outline with a 2px offset. Inputs use their inset ring (§5). Never remove focus styles without a replacement.
- **Hit targets:** at least 28px even when the visible element is smaller (padding or a pseudo-element, as on `link` buttons and the ListRow overlay).
- **Semantics:** follow `06-repository-layout.md` → "Accessible by default". Additionally, `aria-current="page"` on the active nav item, `aria-pressed` on toggle buttons (like, follow), and `aria-busy` on submitting forms.
- **Contrast:** §3. The known gaps (focus ring and selected indicator against white) are listed in ADR 0001 for review.

### Keyboard shortcuts

Single-key shortcuts are ignored while focus is in an `input`, `textarea`, `select` or `[contenteditable]`, while Ctrl, Meta or Alt is held, and while a dialog is open (except `Esc`). They're implemented with one `useHotkeys`-style hook in `web/src/lib/keyboard.ts` (no dependency).

| Key | Where | Action | Lands in |
|---|---|---|---|
| `j` / `k` | Any list or grid: To make grid (reading order), Made list, feed, profile tabs, followers and following, inbox | Move focus to the next or previous item. The focused item shows the selected state and scrolls into view (`block: "nearest"`). | M04 (library), then each list's milestone |
| `Enter` | Focused item | Open it (native link behaviour) | — |
| `/` | Any authenticated page with the sidebar | Focus the user search | M07 |
| `Esc` | Dialog, popover, dropdown, search results | Close the layer and return focus to its trigger. In search, a second press clears and blurs. | Radix, M07 for search |
| `↑` / `↓` | Search results, menus | Move the highlighted option | Radix, M07 |
| `←` / `→` / `S` | Comparison step | Choose left, choose right, too close to call | M06 (existing) |
| `Enter` / `Shift+Enter` | Comment and message composers | Submit / newline | M09, M10 (existing) |

## 9. Extension popup and in-page toast

The extension can't use `next/font` and loads no web fonts (`05-browser-extension.md`). It reuses the colour tokens, radius, type sizes and the yellow-only-for-primary rule in `popup.css`, with:
- Sans: `Inter, ui-sans-serif, system-ui, sans-serif` (used only if the user has Inter installed).
- Serif titles: `Newsreader, "Source Serif 4", Georgia, serif`.
- A light and dark block driven by `prefers-color-scheme`, the same as the web app.
- **Connect your Recipi account** is the popup's primary (yellow) button. **Open in Recipi**, **Add details** and **Try again** are secondary or link buttons.
- The in-page toast keeps its position and behaviour (bottom-right, 280px, shadow DOM). It's restyled as a popover surface: background, 1px border, 8px radius, `shadow-popover`, 12px text.
- The toolbar badge colours are browser UI and stay unchanged.
