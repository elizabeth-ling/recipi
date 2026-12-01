// Reference for web/src/app/layout.tsx (M01). The prescribed part is the font
// variables on <html>; M01 owns metadata and the rest.
import type { Metadata, Viewport } from "next";
import type { ReactNode } from "react";

import { fontVariables } from "@/lib/fonts";

import { Providers } from "./providers";
import "./globals.css";

export const metadata: Metadata = { title: "Recipi" };

export const viewport: Viewport = {
  themeColor: [
    { media: "(prefers-color-scheme: light)", color: "#ffffff" },
    { media: "(prefers-color-scheme: dark)", color: "#141413" },
  ],
};

export default function RootLayout({ children }: { children: ReactNode }) {
  return (
    <html lang="en" className={fontVariables}>
      <body>
        <Providers>{children}</Providers>
      </body>
    </html>
  );
}
