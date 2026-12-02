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

/** Only same-site relative paths, so `?next=` can't send users elsewhere. */
export function safeNext(next: string | null | undefined): string {
  if (!next || !next.startsWith("/") || next.startsWith("//") || next.startsWith("/\\")) {
    return "/";
  }
  return next;
}

/** `/login?next=/settings` (slashes left readable). */
export function loginUrl(next: string): string {
  if (next === "/" || next === "") return "/login";
  return `/login?next=${encodeURIComponent(next).replace(/%2F/gi, "/")}`;
}
