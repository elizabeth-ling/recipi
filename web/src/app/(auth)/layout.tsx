import type { ReactNode } from "react";

/** Auth pages have no sidebar: a centered 320px column (09-ui-ux.md §4). */
export default function AuthLayout({ children }: { children: ReactNode }) {
  return <main className="mx-auto w-full max-w-[320px] px-4 pt-24 pb-12">{children}</main>;
}
