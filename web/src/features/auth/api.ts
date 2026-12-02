import { apiFetch, CSRF_HEADERS } from "@/lib/api/client";
import type { AuthResponse, LoginRequest, SignupRequest } from "@/lib/api/types";

// Auth endpoints send credentials so the browser stores and sends the
// HttpOnly refresh cookie (Path=/api/auth).

export function signupRequest(body: SignupRequest): Promise<AuthResponse> {
  return apiFetch<AuthResponse>("/api/auth/signup", {
    method: "POST",
    json: body,
    auth: false,
    credentials: "include",
  });
}

export function loginRequest(body: LoginRequest): Promise<AuthResponse> {
  return apiFetch<AuthResponse>("/api/auth/login", {
    method: "POST",
    json: body,
    auth: false,
    credentials: "include",
  });
}

export function logoutRequest(): Promise<void> {
  return apiFetch<void>("/api/auth/logout", {
    method: "POST",
    auth: false,
    credentials: "include",
    headers: CSRF_HEADERS,
  });
}

// Placeholder origin for resolving `?next=`; only its equality matters.
const NEXT_BASE = "https://recipi.invalid";
// Control characters and backslashes.
const UNSAFE_NEXT = /[\u0000-\u001f\u007f\\]/;

/**
 * Only same-origin paths, so `?next=` can't send users elsewhere. The URL parser strips tabs and
 * newlines and treats `\` as `/`, so `/\t/evil.example` would resolve off-site: reject those
 * characters, then resolve the path and require that it stays on our origin.
 */
export function safeNext(next: string | null | undefined): string {
  if (!next || !next.startsWith("/") || UNSAFE_NEXT.test(next)) return "/";
  let url: URL;
  try {
    url = new URL(next, NEXT_BASE);
  } catch {
    return "/";
  }
  if (url.origin !== NEXT_BASE) return "/";
  return `${url.pathname}${url.search}${url.hash}`;
}

/** `/login?next=/settings` (slashes left readable). */
export function loginUrl(next: string): string {
  if (next === "/" || next === "") return "/login";
  return `/login?next=${encodeURIComponent(next).replace(/%2F/gi, "/")}`;
}
