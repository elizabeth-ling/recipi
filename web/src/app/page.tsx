"use client";
import { useQuery } from "@tanstack/react-query";

import { healthQueryOptions } from "@/lib/api/health";

export default function HomePage() {
  const health = useQuery(healthQueryOptions);

  const status = health.isPending
    ? "checking…"
    : health.data?.status === "UP"
      ? "UP"
      : "unreachable";

  return (
    <main className="mx-auto max-w-content-narrow px-6 pt-12">
      <h1 className="text-display">Recipi</h1>
      <p className="mt-2 text-body" data-testid="api-status" aria-live="polite">
        API: {status}
      </p>
      {health.data ? (
        <p className="mt-1 text-caption text-fg-tertiary tabular-nums">
          v{health.data.version} · {health.data.commit}
        </p>
      ) : null}
    </main>
  );
}
