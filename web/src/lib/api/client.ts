// Fetch wrapper for the Recipi API (03-api-contract.md). Attaches the in-memory
// access token; on `401 TOKEN_EXPIRED` it refreshes once (cookie) and retries
// the request once. Non-2xx responses are thrown as ApiError (Problem Details).
import { tokenStore } from "@/lib/auth/tokenStore";

import { ApiError, type ProblemDetails } from "./errors";
import type { AuthResponse } from "./types";

export { ApiError, type FieldError, type ProblemDetails } from "./errors";

export const API_BASE_URL = process.env.NEXT_PUBLIC_API_BASE_URL ?? "http://localhost:8080";

/** Required on the cookie endpoints (refresh, logout) — CSRF defence, 08-security.md. */
export const CSRF_HEADERS = { "X-Requested-With": "recipi-web" } as const;

export interface ApiFetchInit extends RequestInit {
  /** JSON body; serialised and sent with Content-Type application/json. */
  json?: unknown;
  /** Send the access token (default true). */
  auth?: boolean;
}

type SessionListener = (session: AuthResponse | null) => void;
let sessionListener: SessionListener | null = null;

/**
 * AuthProvider registers here to hear about refreshes made by the client
 * (new user data) and about the session ending (refresh failed).
 */
export function setSessionListener(listener: SessionListener | null): void {
  sessionListener = listener;
}

let refreshInFlight: Promise<AuthResponse> | null = null;

/** Web Lock shared by every tab of this origin while a refresh is in flight. */
export const REFRESH_LOCK = "recipi-refresh";

function postRefresh(): Promise<AuthResponse> {
  return apiFetch<AuthResponse>("/api/auth/refresh", {
    method: "POST",
    auth: false,
    credentials: "include",
    headers: CSRF_HEADERS,
  });
}

/**
 * Runs the refresh under a cross-tab Web Lock, so a second tab waits and then
 * sends the already-rotated cookie instead of the old one (which the server
 * would treat as reuse and revoke the whole family). Without the Locks API it
 * falls back to the per-tab guard only.
 */
async function refreshAcrossTabs(): Promise<AuthResponse> {
  const locks = typeof navigator === "undefined" ? undefined : navigator.locks;
  if (!locks) return postRefresh();
  // lib.dom types the result as Promise<Promise<T>>; awaiting flattens it.
  return await locks.request(REFRESH_LOCK, postRefresh);
}

/**
 * POST /api/auth/refresh. Concurrent callers share one request, because the
 * server rotates the cookie and treats a second use of the old one as reuse.
 */
export function refreshSession(): Promise<AuthResponse> {
  if (!refreshInFlight) {
    refreshInFlight = (async () => {
      // A login or logout that finishes while this refresh is in flight owns the
      // token store; a late refresh result must not overwrite or clear it.
      const before = tokenStore.get();
      try {
        const session = await refreshAcrossTabs();
        if (tokenStore.get() === before) tokenStore.set(session.accessToken);
        return session;
      } catch (error) {
        if (tokenStore.get() === before) tokenStore.clear();
        throw error;
      }
    })().finally(() => {
      refreshInFlight = null;
    });
  }
  return refreshInFlight;
}

export async function apiFetch<T>(path: string, init: ApiFetchInit = {}): Promise<T> {
  const response = await send(path, init);
  if (response.ok) return parse<T>(response);

  const problem = await readProblem(response);
  const useAuth = init.auth !== false;
  if (useAuth && response.status === 401 && problem.code === "TOKEN_EXPIRED") {
    let session: AuthResponse;
    try {
      session = await refreshSession();
    } catch (refreshError) {
      sessionListener?.(null);
      throw refreshError;
    }
    sessionListener?.(session);
    const retried = await send(path, init);
    if (retried.ok) return parse<T>(retried);
    throw new ApiError(retried.status, await readProblem(retried));
  }
  throw new ApiError(response.status, problem);
}

function send(path: string, init: ApiFetchInit): Promise<Response> {
  const { json, auth = true, ...rest } = init;
  const headers = new Headers(rest.headers);
  if (!headers.has("Accept")) headers.set("Accept", "application/json");
  const token = tokenStore.get();
  if (auth && token) headers.set("Authorization", `Bearer ${token}`);
  let body = rest.body;
  if (json !== undefined) {
    headers.set("Content-Type", "application/json");
    body = JSON.stringify(json);
  }
  return fetch(`${API_BASE_URL}${path}`, { ...rest, headers, body });
}

async function parse<T>(response: Response): Promise<T> {
  if (response.status === 204) return undefined as T;
  return (await response.json()) as T;
}

async function readProblem(response: Response): Promise<ProblemDetails> {
  const contentType = response.headers.get("Content-Type") ?? "";
  if (!contentType.includes("json")) {
    return { status: response.status, title: response.statusText || undefined };
  }
  try {
    return (await response.json()) as ProblemDetails;
  } catch {
    return { status: response.status };
  }
}
