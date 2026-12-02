"use client";
import { usePathname, useRouter } from "next/navigation";
import { useEffect, type ReactNode } from "react";

import { loginUrl } from "@/features/auth/api";

import { useSession } from "./useSession";

/** Authenticated routes: logged-out visitors go to /login?next=<path>. */
export function RequireAuth({ children }: { children: ReactNode }) {
  const { status, endReason } = useSession();
  const router = useRouter();
  const pathname = usePathname();

  useEffect(() => {
    if (status === "unauthenticated") {
      if (endReason === "logout") {
        router.replace("/login");
        return;
      }
      const search = typeof window === "undefined" ? "" : window.location.search;
      router.replace(loginUrl(`${pathname}${search}`));
    }
  }, [status, endReason, pathname, router]);

  if (status !== "authenticated") {
    // Static placeholder while the session resolves (no spinners, 09-ui-ux.md §7).
    return <div aria-busy="true" className="min-h-dvh" />;
  }
  return <>{children}</>;
}
