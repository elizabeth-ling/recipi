// The access token lives only in this module's memory (08-security.md): never in
// localStorage, sessionStorage, cookies, or URLs.

let accessToken: string | null = null;

export const tokenStore = {
  get(): string | null {
    return accessToken;
  },
  set(token: string): void {
    accessToken = token;
  },
  clear(): void {
    accessToken = null;
  },
};
