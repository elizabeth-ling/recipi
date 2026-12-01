# spec/ui — reference implementation of 09-ui-ux.md

These files are copied into `web/` when the app is scaffolded. They're written against the stack in `06-repository-layout.md` (Next.js App Router, React 19, Tailwind v4, shadcn/ui on `radix-ui`, `motion`, `lucide-react`, `sonner`). They type-check under `strict` TypeScript and `globals.css` compiles with Tailwind v4. They have not been run inside the real app, which doesn't exist until M01.

| File | Copy to | Milestone |
|---|---|---|
| `globals.css` | `web/src/app/globals.css` | M01 |
| `fonts.ts` | `web/src/lib/fonts.ts` | M01 |
| `layout.tsx` | merge into `web/src/app/layout.tsx` (font variables on `<html>`, viewport theme colours) | M01 |
| `providers.tsx` | merge into `web/src/app/providers.tsx` (`MotionConfig`, `TooltipProvider`, `Toaster`) | M01 |
| `motion.ts` | `web/src/lib/motion.ts` | M01 |
| `utils.ts` | `web/src/lib/utils.ts` (`cn`) | M01 |
| `components/ui/button.tsx`, `input.tsx`, `textarea.tsx` | `web/src/components/ui/` | M02 |
| `components/ui/dropdown-menu.tsx`, `popover.tsx`, `tooltip.tsx`, `sonner.tsx`, `dialog.tsx` | `web/src/components/ui/` | M02 (avatar menu, mobile nav sheet, toasts) |
| `components/ui/badge.tsx`, `tabs.tsx` | `web/src/components/ui/` | M04 |
| `components/EmptyState.tsx` | `web/src/components/EmptyState.tsx` | M04 |
| `components/ListRow.tsx` | `web/src/components/ListRow.tsx` | M04 |
| `components/Highlight.tsx` | `web/src/components/Highlight.tsx` | M06 |

`components.json` (created by `shadcn init` in M01): style `new-york`, `tsx: true`, `rsc: true`, `tailwind.css: "src/app/globals.css"`, `tailwind.baseColor: "stone"`, `cssVariables: true`, `iconLibrary: "lucide"`, aliases `@/components`, `@/components/ui`, `@/lib`, `@/lib/utils`. After `shadcn init`, put this folder's `globals.css` back: `init` rewrites it.
