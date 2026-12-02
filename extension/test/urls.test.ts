import { describe, expect, it } from "vitest";

import { isSupportedUrl } from "../src/lib/urls";

describe("isSupportedUrl", () => {
  it.each([
    "http://example.com/recipe",
    "https://www.example.com/recipes/pasta?utm_source=x#step-2",
    "https://chrome.google.com/search",
  ])("accepts %s", (url) => {
    expect(isSupportedUrl(url)).toBe(true);
  });

  it.each([
    "chrome://extensions",
    "chrome-extension://abcdefghijklmnop/popup.html",
    "about:blank",
    "file:///Users/me/recipe.html",
    "data:text/html,<p>hi</p>",
    "https://chromewebstore.google.com/detail/recipi/abc",
    "https://chromewebstore.google.com",
    "https://chrome.google.com/webstore/detail/recipi/abc",
    "https://chrome.google.com/webstore",
    "not a url",
    "",
  ])("rejects %s", (url) => {
    expect(isSupportedUrl(url)).toBe(false);
  });
});
