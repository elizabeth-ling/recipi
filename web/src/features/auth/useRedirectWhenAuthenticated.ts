"use client";
import { useRouter, useSearchParams } from "next/navigation";
import { useEffect } from "react";

import { useSession } from "@/lib/auth/useSession";

import { safeNext } from "./api";

/** On /login and /signup: once there is a session, go to `?next=` (or the feed). */
export function useRedirectWhenAuthenticated(): string {
  const { status } = useSession();
  const router = useRouter();
  const next = safeNext(useSearchParams().get("next"));

  useEffect(() => {
    if (status === "authenticated") router.replace(next);
  }, [status, next, router]);

  return next;
}
