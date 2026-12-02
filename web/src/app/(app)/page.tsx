"use client";
import { useQuery } from "@tanstack/react-query";

import { healthQueryOptions } from "@/lib/api/health";
import { useSession } from "@/lib/auth/useSession";

// TODO(M08): the ranked feed replaces this placeholder.
export default function FeedPage() {
  const { user } = useSession();
  const health = useQuery(healthQueryOptions);

  const status = health.isPending
    ? "checking…"
    : health.data?.status === "UP"
      ? "UP"
      : "unreachable";

  return (
    <main className="mx-auto max-w-content-narrow px-6 pt-12">
      <h2 className="text-title">Welcome, {user?.displayName}</h2>
      <p className="mt-1 max-w-prose text-body text-fg-secondary">
        Your feed will show what the people you follow save and cook.
      </p>
      <p className="mt-6 text-caption text-fg-tertiary tabular-nums" aria-live="polite">
        <span data-testid="api-status">API: {status}</span>
        {health.data ? ` · v${health.data.version} · ${health.data.commit}` : null}
      </p>
    </main>
  );
}
