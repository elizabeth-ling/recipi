import { afterEach, describe, expect, it, vi } from "vitest";

import { tokenStore } from "@/lib/auth/tokenStore";

import { API_BASE_URL, ApiError, apiFetch, REFRESH_LOCK, refreshSession } from "./client";

function jsonResponse(body: unknown, status: number, contentType = "application/json") {
  return new Response(JSON.stringify(body), { status, headers: { "Content-Type": contentType } });
}

describe("apiFetch", () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it("parses a successful JSON response", async () => {
    const fetchMock = vi
      .fn()
      .mockResolvedValue(jsonResponse({ status: "UP", version: "0.1.0", commit: "abc1234" }, 200));
    vi.stubGlobal("fetch", fetchMock);

    const body = await apiFetch<{ status: string; version: string }>("/api/health");

    expect(body).toEqual({ status: "UP", version: "0.1.0", commit: "abc1234" });
    expect(fetchMock).toHaveBeenCalledOnce();
    const [url, init] = fetchMock.mock.calls[0] as [string, RequestInit];
    expect(url).toBe(`${API_BASE_URL}/api/health`);
    expect(new Headers(init.headers).get("Accept")).toBe("application/json");
  });

  it("throws ApiError with status, code and detail for Problem Details", async () => {
    vi.stubGlobal(
      "fetch",
      vi.fn().mockResolvedValue(
        jsonResponse(
          {
            type: "about:blank",
            title: "Validation failed",
            status: 400,
            code: "VALIDATION_FAILED",
            detail: "One or more fields are invalid.",
            errors: [{ field: "username", message: "must match ^[a-z0-9_]{3,20}$" }],
            requestId: "5f0c3c1e-8a63-4b8e-9f7e-0b8e5d1d2a41",
          },
          400,
          "application/problem+json",
        ),
      ),
    );

    const error = await apiFetch("/api/anything").catch((e: unknown) => e);

    expect(error).toBeInstanceOf(ApiError);
    const apiError = error as ApiError;
    expect(apiError.status).toBe(400);
    expect(apiError.code).toBe("VALIDATION_FAILED");
    expect(apiError.detail).toBe("One or more fields are invalid.");
    expect(apiError.errors).toEqual([
      { field: "username", message: "must match ^[a-z0-9_]{3,20}$" },
    ]);
    expect(apiError.requestId).toBe("5f0c3c1e-8a63-4b8e-9f7e-0b8e5d1d2a41");
    expect(apiError.message).toBe("One or more fields are invalid.");
  });

  it("throws ApiError with code UNKNOWN for a non-JSON error body", async () => {
    vi.stubGlobal(
      "fetch",
      vi.fn().mockResolvedValue(
        new Response("<html>Bad gateway</html>", {
          status: 502,
          statusText: "Bad Gateway",
          headers: { "Content-Type": "text/html" },
        }),
      ),
    );

    const error = (await apiFetch("/api/health").catch((e: unknown) => e)) as ApiError;

    expect(error).toBeInstanceOf(ApiError);
    expect(error.status).toBe(502);
    expect(error.code).toBe("UNKNOWN");
    expect(error.detail).toBeUndefined();
  });
});

describe("refreshSession", () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it("shares one request between concurrent callers", async () => {
    const fetchMock = vi
      .fn()
      .mockResolvedValue(
        jsonResponse({ accessToken: "t", expiresIn: 900, user: { username: "alex" } }, 200),
      );
    vi.stubGlobal("fetch", fetchMock);

    const [a, b] = await Promise.all([refreshSession(), refreshSession()]);

    expect(a).toBe(b);
    expect(fetchMock).toHaveBeenCalledOnce();
  });
  it("leaves a token set during the refresh alone when the refresh fails late", async () => {
    let fail: (response: Response) => void = () => {};
    vi.stubGlobal(
      "fetch",
      vi.fn().mockReturnValue(
        new Promise<Response>((resolve) => {
          fail = resolve;
        }),
      ),
    );
    tokenStore.clear();

    const refresh = refreshSession();
    tokenStore.set("from-login");
    fail(jsonResponse({ status: 401, code: "REFRESH_TOKEN_INVALID" }, 401));

    await expect(refresh).rejects.toBeInstanceOf(ApiError);
    expect(tokenStore.get()).toBe("from-login");
    tokenStore.clear();
  });

  it("holds the cross-tab Web Lock while refreshing", async () => {
    const events: string[] = [];
    const fetchMock = vi.fn().mockImplementation(() => {
      events.push("fetch");
      return Promise.resolve(
        jsonResponse({ accessToken: "t", expiresIn: 900, user: { username: "alex" } }, 200),
      );
    });
    const request = vi.fn(async (name: string, callback: () => Promise<unknown>) => {
      events.push(`acquire ${name}`);
      const result = await callback();
      events.push(`release ${name}`);
      return result;
    });
    vi.stubGlobal("fetch", fetchMock);
    vi.stubGlobal("navigator", { locks: { request } });

    await refreshSession();

    expect(request).toHaveBeenCalledOnce();
    expect(events).toEqual([`acquire ${REFRESH_LOCK}`, "fetch", `release ${REFRESH_LOCK}`]);
  });
});
