import { expect, test } from "@playwright/test";

import { newUser, signUpViaUi } from "../fixtures/users";

// Since M02 the home page needs a session (ADR 0003 A12): logged out it
// redirects to /login; logged in it shows the API health line.
test("logged-out home redirects to login", async ({ page }) => {
  await page.goto("/");

  await expect(page).toHaveURL("/login");
  await expect(page.getByRole("heading", { level: 1, name: "Log in" })).toBeVisible();
});

test("home page shows the API is up", async ({ page }) => {
  await signUpViaUi(page, newUser());

  await expect(page.getByTestId("api-status")).toHaveText("API: UP");
});

// ADR 0001 item 11: the served Inter must keep cv11 (single-storey a) and
// ss01 (open digits). Render the same text in the same box with a feature off
// and on and compare pixels; a feature Inter lacks ("zzzz") is the control
// that must render identically.
test("body text renders Inter with cv11 and ss01", async ({ page }) => {
  await page.goto("/login");
  await page.evaluate(() => document.fonts.ready);

  const bodyFeatures = await page.evaluate(
    () => getComputedStyle(document.body).fontFeatureSettings,
  );
  expect(bodyFeatures).toContain('"cv11"');
  expect(bodyFeatures).toContain('"ss01"');

  await page.evaluate(() => {
    const probe = document.createElement("div");
    probe.id = "font-probe";
    probe.style.cssText =
      "position:fixed;top:0;left:0;width:400px;height:80px;font-size:48px;line-height:64px;background:#fff;color:#000";
    document.body.append(probe);
  });
  const probe = page.locator("#font-probe");
  const render = async (sample: string, settings: string) => {
    await probe.evaluate(
      (element, { sample, settings }) => {
        element.textContent = sample;
        element.style.fontFeatureSettings = settings;
      },
      { sample, settings },
    );
    return probe.screenshot();
  };
  const changesGlyphs = async (feature: string, sample: string) =>
    !(await render(sample, "normal")).equals(await render(sample, `"${feature}"`));

  expect(await changesGlyphs("zzzz", "aaaa 134679"), "control feature").toBe(false);
  expect(await changesGlyphs("cv11", "aaaa"), "cv11 single-storey a").toBe(true);
  expect(await changesGlyphs("ss01", "134679"), "ss01 open digits").toBe(true);
});
