const BLOCKED_PREFIXES = [
  "https://chromewebstore.google.com/",
  "https://chrome.google.com/webstore/",
];

/**
 * Whether the extension may run on a page: only http(s) pages, and never the
 * Chrome Web Store (Chrome blocks script injection there).
 */
export function isSupportedUrl(url: string): boolean {
  let parsed: URL;
  try {
    parsed = new URL(url);
  } catch {
    return false;
  }
  if (parsed.protocol !== "http:" && parsed.protocol !== "https:") {
    return false;
  }
  const normalized = parsed.href;
  return !BLOCKED_PREFIXES.some(
    (prefix) => normalized === prefix.slice(0, -1) || normalized.startsWith(prefix),
  );
}
