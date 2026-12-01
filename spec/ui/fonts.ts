// Copy to web/src/lib/fonts.ts (M01). Spec: spec/09-ui-ux.md §2.
// next/font self-hosts both families at build time (no runtime request to
// Google, so the CSP stays font-src 'self' via default-src). Apply both
// `.variable` classes to <html> (not <body>): globals.css resolves
// --font-sans / --font-serif on :root from --font-inter / --font-newsreader.
import { Inter, Newsreader } from "next/font/google";

export const inter = Inter({
  subsets: ["latin"],
  variable: "--font-inter",
  display: "swap",
  // Variable font; only 400 and 500 are used (enforced by the theme, which
  // defines no other font-weight utilities).
});

export const newsreader = Newsreader({
  subsets: ["latin"],
  variable: "--font-newsreader",
  display: "swap",
  style: ["normal", "italic"],
  // Optical sizing makes the 28px display and 16px subtitle both look right.
  axes: ["opsz"],
  fallback: ["Source Serif 4", "Georgia", "serif"],
});

export const fontVariables = `${inter.variable} ${newsreader.variable}`;
