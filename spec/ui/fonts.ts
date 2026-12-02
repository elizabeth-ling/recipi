// Copy to web/src/lib/fonts.ts (M01). Spec: spec/09-ui-ux.md §2.
// next/font self-hosts both families at build time (no runtime request to
// Google, so the CSP stays font-src 'self' via default-src). Apply both
// `.variable` classes to <html> (not <body>): globals.css resolves
// --font-sans / --font-serif on :root from --font-inter / --font-newsreader.
import { Newsreader } from "next/font/google";
import localFont from "next/font/local";

// Inter is self-hosted (ADR 0001 item 11, ADR 0002): the Google Fonts subset
// drops the cv11/ss01 features the spec relies on. The file is the official
// InterVariable v4.1 subset to Google's "latin" range with every OpenType
// feature kept (web/src/fonts/README.md). Variable font; only 400 and 500 are
// used (enforced by the theme, which defines no other font-weight utilities).
export const inter = localFont({
  src: "../fonts/InterVariable-latin.woff2",
  weight: "100 900",
  style: "normal",
  variable: "--font-inter",
  display: "swap",
  fallback: ["ui-sans-serif", "system-ui", "sans-serif"],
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
