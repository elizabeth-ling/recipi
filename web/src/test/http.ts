import { vi } from "vitest";

export function json(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": status >= 400 ? "application/problem+json" : "application/json" },
  });
}

export function problem(status: number, code: string, detail: string, errors: unknown[] = []) {
  return json(
    { type: "about:blank", title: code, status, code, detail, errors, requestId: "r-1" },
    status,
  );
}

export const ME = {
  id: "7c0e0000-0000-4000-8000-000000000001",
  email: "alex@example.com",
  username: "alex",
  displayName: "Alex Kim",
  bio: "",
  avatar: null,
  createdAt: "2026-12-01T22:17:03.120Z",
};

export function session(accessToken: string) {
  return { accessToken, expiresIn: 900, user: ME };
}

type Handler = (url: string, init: RequestInit) => Response | Promise<Response>;

/** Stubs global fetch; `routes` are consumed in order per path. */
export function stubFetch(routes: Record<string, Array<Response | Handler>>) {
  const calls: Array<{ url: string; init: RequestInit }> = [];
  const fetchMock = vi.fn(async (input: RequestInfo | URL, init: RequestInit = {}) => {
    const url = String(input);
    calls.push({ url, init });
    const path = new URL(url).pathname;
    const queue = routes[path];
    const next = queue?.shift();
    if (!next) throw new Error(`Unexpected fetch ${init.method ?? "GET"} ${path}`);
    return typeof next === "function" ? next(url, init) : next;
  });
  vi.stubGlobal("fetch", fetchMock);
  return { fetchMock, calls };
}
