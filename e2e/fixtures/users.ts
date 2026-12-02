import { expect, type Page } from "@playwright/test";

export interface TestUser {
  email: string;
  username: string;
  displayName: string;
  password: string;
}

/** A unique user per call (usernames are ≤ 20 chars: "e2e" + 12). */
export function newUser(): TestUser {
  const id = (Date.now().toString(36) + Math.random().toString(36).slice(2)).slice(-12);
  return {
    email: `e2e-${id}@example.com`,
    username: `e2e${id}`,
    displayName: `E2E ${id}`,
    password: `plum tart ${id}`,
  };
}

/** Signs up through the UI and returns the access token from the API response. */
export async function signUpViaUi(page: Page, user: TestUser): Promise<string> {
  await page.goto("/signup");
  await page.getByLabel("Email").fill(user.email);
  await page.getByLabel("Username").fill(user.username);
  await page.getByLabel("Display name").fill(user.displayName);
  await page.getByLabel("Password").fill(user.password);
  const signup = page.waitForResponse(
    (r) => r.url().endsWith("/api/auth/signup") && r.request().method() === "POST",
  );
  await page.getByRole("button", { name: "Create account" }).click();
  const response = await signup;
  expect(response.status()).toBe(201);
  const body = (await response.json()) as { accessToken: string };
  await expect(page).toHaveURL("/");
  return body.accessToken;
}
