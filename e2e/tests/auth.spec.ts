import { expect, test, type Page } from "@playwright/test";

import { newUser, signUpViaUi } from "../fixtures/users";

async function expectLoggedInAs(page: Page, displayName: string) {
  await expect(page.getByRole("heading", { name: `Welcome, ${displayName}` })).toBeVisible();
  await expect(page.getByRole("navigation", { name: "Main" })).toBeVisible();
}

async function expectTokenNotStored(page: Page, token: string) {
  const stored = await page.evaluate(() => ({
    local: JSON.stringify({ ...localStorage }),
    session: JSON.stringify({ ...sessionStorage }),
    cookie: document.cookie,
  }));
  expect(stored.local).not.toContain(token);
  expect(stored.session).not.toContain(token);
  expect(stored.cookie).not.toContain(token);
}

test("signup → reload → logout → login → settings update shows on profile", async ({ page }) => {
  const user = newUser();

  // Sign up: lands on / logged in.
  const accessToken = await signUpViaUi(page, user);
  await expectLoggedInAs(page, user.displayName);
  await expectTokenNotStored(page, accessToken);

  // Reload keeps the session (refresh cookie → new access token in memory).
  const refresh = page.waitForResponse((r) => r.url().endsWith("/api/auth/refresh"));
  await page.reload();
  const refreshed = await refresh;
  expect(refreshed.status()).toBe(200);
  const { accessToken: afterReload } = (await refreshed.json()) as { accessToken: string };
  await expectLoggedInAs(page, user.displayName);
  await expectTokenNotStored(page, afterReload);

  // Log out from the avatar menu → /login.
  await page.getByRole("button", { name: user.displayName }).click();
  await page.getByRole("menuitem", { name: "Log out" }).click();
  await expect(page).toHaveURL("/login");

  // Logged out, /settings redirects to /login?next=/settings …
  await page.goto("/settings");
  await expect(page).toHaveURL("/login?next=/settings");

  // … and logging in (with the username, any case) returns there.
  await page.getByLabel("Username or email").fill(user.username.toUpperCase());
  await page.getByLabel("Password").fill(user.password);
  await page.getByRole("button", { name: "Log in" }).click();
  await expect(page).toHaveURL("/settings");
  await expect(page.getByRole("heading", { level: 1, name: "Settings" })).toBeVisible();

  // Update display name and bio.
  const newName = `${user.displayName} K.`;
  await page.getByLabel("Display name").fill(newName);
  await page.getByLabel("Bio").fill("Weeknight cook. Mostly noodles.");
  await page.getByRole("button", { name: "Save" }).click();
  await expect(page.getByText("Profile saved")).toBeVisible();

  // The profile page shows the update.
  await page.getByRole("button", { name: newName }).click();
  await page.getByRole("menuitem", { name: "Profile" }).click();
  await expect(page).toHaveURL(`/u/${user.username}`);
  await expect(page.getByRole("heading", { level: 1, name: newName })).toBeVisible();
  await expect(page.getByText(`@${user.username}`)).toBeVisible();
  await expect(page.getByText("Weeknight cook. Mostly noodles.")).toBeVisible();
});

test("login form shows the API error for wrong credentials", async ({ page }) => {
  await page.goto("/login");
  await page.getByLabel("Username or email").fill(newUser().username);
  await page.getByLabel("Password").fill("not the password");
  await page.getByRole("button", { name: "Log in" }).click();

  await expect(page.getByRole("alert").filter({ hasText: /\S/ })).toHaveText(
    "Incorrect username, email or password.",
  );
  await expect(page).toHaveURL("/login");
});

test("signup shows field errors from the API", async ({ page }) => {
  const user = newUser();
  await page.goto("/signup");
  await page.getByLabel("Email").fill(user.email);
  await page.getByLabel("Username").fill("admin");
  await page.getByLabel("Display name").fill(user.displayName);
  await page.getByLabel("Password").fill("1234567890");
  await page.getByRole("button", { name: "Create account" }).click();

  await expect(page.getByText("is reserved")).toBeVisible();
  await expect(page.getByText("is too common")).toBeVisible();
  await expect(page).toHaveURL("/signup");
});

test("below 768px the nav opens in a sheet", async ({ page }) => {
  await page.setViewportSize({ width: 390, height: 800 });
  const user = newUser();
  await signUpViaUi(page, user);

  await page.getByRole("button", { name: "Open navigation" }).click();
  const sheet = page.getByRole("dialog", { name: "Navigation" });
  await expect(sheet).toBeVisible();
  await sheet.getByRole("link", { name: "Library" }).click();
  await expect(page).toHaveURL("/library");
  await expect(sheet).toBeHidden();
});
