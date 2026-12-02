import { describe, expect, it } from "vitest";

import { loginUrl, safeNext } from "./api";

describe("safeNext", () => {
  it.each([
    ["/settings", "/settings"],
    ["/u/alex?tab=made#top", "/u/alex?tab=made#top"],
    ["/a/../settings", "/settings"],
    ["/", "/"],
  ])("keeps the same-origin path %j", (next, expected) => {
    expect(safeNext(next)).toBe(expected);
  });

  it.each([
    null,
    undefined,
    "",
    "settings",
    "//evil.example",
    "/\\evil.example",
    "/\t/evil.example",
    "/\n/evil.example",
    "/\r/evil.example",
    "\t//evil.example",
    "/\u0000/evil.example",
    "https://evil.example/",
    "javascript:alert(1)",
  ])("falls back to / for %j", (next) => {
    expect(safeNext(next)).toBe("/");
  });

  it("never resolves to another origin", () => {
    for (const next of ["/\t/evil.example", "/\\evil.example", "//evil.example"]) {
      expect(new URL(safeNext(next), "https://recipi.example").origin).toBe(
        "https://recipi.example",
      );
    }
  });
});

describe("loginUrl", () => {
  it("keeps slashes readable and omits next for /", () => {
    expect(loginUrl("/settings")).toBe("/login?next=/settings");
    expect(loginUrl("/")).toBe("/login");
  });
});
