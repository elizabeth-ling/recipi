// @vitest-environment jsdom
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { cleanup, render, screen, waitFor } from "@testing-library/react";
import type { ReactNode } from "react";
import { afterEach, describe, expect, it, vi } from "vitest";

import { apiFetch, API_BASE_URL } from "@/lib/api/client";
import { ApiError } from "@/lib/api/errors";
import type { Me } from "@/lib/api/types";
import { AuthProvider } from "@/lib/auth/AuthProvider";
import { tokenStore } from "@/lib/auth/tokenStore";
import { useSession } from "@/lib/auth/useSession";
import { ME, problem, session, json, stubFetch } from "@/test/http";

function Status() {
  const { status, user } = useSession();
  return (
    <p data-testid="status">
      {status}
      {user ? ` as ${user.username}` : ""}
    </p>
  );
}

function wrapper({ children }: { children: ReactNode }) {
  return (
    <QueryClientProvider client={new QueryClient()}>
      <AuthProvider>{children}</AuthProvider>
    </QueryClientProvider>
  );
}

function header(init: RequestInit, name: string): string | null {
  return new Headers(init.headers).get(name);
}

afterEach(() => {
  cleanup();
  tokenStore.clear();
  vi.unstubAllGlobals();
});

describe("AuthProvider", () => {
  it("refreshes on mount and becomes authenticated", async () => {
    const { calls } = stubFetch({ "/api/auth/refresh": [json(session("token-1"))] });

    render(<Status />, { wrapper });

    expect(screen.getByTestId("status").textContent).toBe("loading");
    await waitFor(() =>
      expect(screen.getByTestId("status").textContent).toBe("authenticated as alex"),
    );
    expect(calls).toHaveLength(1);
    const call = calls[0]!;
    expect(call.url).toBe(`${API_BASE_URL}/api/auth/refresh`);
    expect(call.init.method).toBe("POST");
    expect(call.init.credentials).toBe("include");
    expect(header(call.init, "X-Requested-With")).toBe("recipi-web");
    expect(tokenStore.get()).toBe("token-1");
  });

  it("is unauthenticated when the refresh cookie is rejected", async () => {
    stubFetch({
      "/api/auth/refresh": [problem(401, "REFRESH_TOKEN_INVALID", "Please log in again.")],
    });

    render(<Status />, { wrapper });

    await waitFor(() => expect(screen.getByTestId("status").textContent).toBe("unauthenticated"));
    expect(tokenStore.get()).toBeNull();
  });

  it("refreshes and retries a request once on 401 TOKEN_EXPIRED", async () => {
    const renamed: Me = { ...ME, displayName: "Alex K." };
    const { calls } = stubFetch({
      "/api/auth/refresh": [json(session("token-1")), json(session("token-2"))],
      "/api/me": [problem(401, "TOKEN_EXPIRED", "Access token expired."), json(renamed)],
    });
    render(<Status />, { wrapper });
    await waitFor(() =>
      expect(screen.getByTestId("status").textContent).toBe("authenticated as alex"),
    );

    const me = await apiFetch<Me>("/api/me");

    expect(me.displayName).toBe("Alex K.");
    const meCalls = calls.filter((c) => c.url.endsWith("/api/me"));
    expect(meCalls).toHaveLength(2);
    expect(header(meCalls[0]!.init, "Authorization")).toBe("Bearer token-1");
    expect(header(meCalls[1]!.init, "Authorization")).toBe("Bearer token-2");
    expect(calls.filter((c) => c.url.endsWith("/api/auth/refresh"))).toHaveLength(2);
    expect(tokenStore.get()).toBe("token-2");
  });

  it("retries only once, and does not refresh on other 401s", async () => {
    const { calls } = stubFetch({
      "/api/auth/refresh": [json(session("token-1")), json(session("token-2"))],
      "/api/me": [
        problem(401, "TOKEN_EXPIRED", "Access token expired."),
        problem(401, "TOKEN_EXPIRED", "Access token expired."),
        problem(401, "UNAUTHENTICATED", "Log in to continue."),
      ],
    });
    render(<Status />, { wrapper });
    await waitFor(() => expect(tokenStore.get()).toBe("token-1"));

    const first = await apiFetch("/api/me").catch((e: unknown) => e);
    const second = await apiFetch("/api/me").catch((e: unknown) => e);

    expect(first).toBeInstanceOf(ApiError);
    expect((first as ApiError).code).toBe("TOKEN_EXPIRED");
    expect((second as ApiError).code).toBe("UNAUTHENTICATED");
    expect(calls.filter((c) => c.url.endsWith("/api/me"))).toHaveLength(3);
    expect(calls.filter((c) => c.url.endsWith("/api/auth/refresh"))).toHaveLength(2);
  });

  it("logs out when the retry's refresh fails", async () => {
    stubFetch({
      "/api/auth/refresh": [
        json(session("token-1")),
        problem(401, "REFRESH_TOKEN_INVALID", "Please log in again."),
      ],
      "/api/me": [problem(401, "TOKEN_EXPIRED", "Access token expired.")],
    });
    render(<Status />, { wrapper });
    await waitFor(() =>
      expect(screen.getByTestId("status").textContent).toBe("authenticated as alex"),
    );

    await expect(apiFetch("/api/me")).rejects.toBeInstanceOf(ApiError);

    await waitFor(() => expect(screen.getByTestId("status").textContent).toBe("unauthenticated"));
    expect(tokenStore.get()).toBeNull();
  });

  it("never writes the access token to web storage or cookies", async () => {
    stubFetch({ "/api/auth/refresh": [json(session("secret-token"))] });

    render(<Status />, { wrapper });
    await waitFor(() => expect(tokenStore.get()).toBe("secret-token"));

    const stored = [
      ...Object.values({ ...window.localStorage }),
      ...Object.values({ ...window.sessionStorage }),
      document.cookie,
    ].join("|");
    expect(stored).not.toContain("secret-token");
  });
});
