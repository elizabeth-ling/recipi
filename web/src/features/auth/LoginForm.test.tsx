// @vitest-environment jsdom
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";
import type { ReactNode } from "react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import { AuthProvider } from "@/lib/auth/AuthProvider";
import { tokenStore } from "@/lib/auth/tokenStore";
import { json, problem, session, stubFetch } from "@/test/http";

import { LoginForm } from "./LoginForm";
import { SignupForm } from "./SignupForm";

const replace = vi.fn();
let search = new URLSearchParams();

vi.mock("next/navigation", () => ({
  useRouter: () => ({ replace, push: vi.fn() }),
  useSearchParams: () => search,
  usePathname: () => "/login",
}));

function wrapper({ children }: { children: ReactNode }) {
  return (
    <QueryClientProvider client={new QueryClient()}>
      <AuthProvider>{children}</AuthProvider>
    </QueryClientProvider>
  );
}

const loggedOut = () => problem(401, "REFRESH_TOKEN_INVALID", "Please log in again.");

beforeEach(() => {
  search = new URLSearchParams();
  replace.mockReset();
});

afterEach(() => {
  cleanup();
  tokenStore.clear();
  vi.unstubAllGlobals();
});

function fill(label: string, value: string) {
  fireEvent.change(screen.getByLabelText(label), { target: { value } });
}

describe("LoginForm", () => {
  it("shows field errors from Problem Details next to their inputs", async () => {
    stubFetch({
      "/api/auth/refresh": [loggedOut()],
      "/api/auth/login": [
        problem(400, "VALIDATION_FAILED", "One or more fields are invalid.", [
          { field: "login", message: "must not be blank" },
          { field: "password", message: "must not be null" },
        ]),
      ],
    });
    render(<LoginForm />, { wrapper });

    fireEvent.click(screen.getByRole("button", { name: "Log in" }));

    expect(await screen.findByText("must not be blank")).toBeTruthy();
    expect(screen.getByText("must not be null")).toBeTruthy();
    const login = screen.getByLabelText("Username or email");
    expect(login.getAttribute("aria-invalid")).toBe("true");
    expect(document.getElementById(login.getAttribute("aria-describedby")!)?.textContent).toBe(
      "must not be blank",
    );
    expect(replace).not.toHaveBeenCalled();
  });

  it("shows the API detail for invalid credentials", async () => {
    stubFetch({
      "/api/auth/refresh": [loggedOut()],
      "/api/auth/login": [
        problem(401, "INVALID_CREDENTIALS", "Incorrect username, email or password."),
      ],
    });
    render(<LoginForm />, { wrapper });
    fill("Username or email", "alex");
    fill("Password", "wrong password");

    fireEvent.click(screen.getByRole("button", { name: "Log in" }));

    expect((await screen.findByRole("alert")).textContent).toBe(
      "Incorrect username, email or password.",
    );
  });

  it("logs in and goes to ?next=", async () => {
    search = new URLSearchParams({ next: "/settings" });
    const { calls } = stubFetch({
      "/api/auth/refresh": [loggedOut()],
      "/api/auth/login": [json(session("token-1"))],
    });
    render(<LoginForm />, { wrapper });
    fill("Username or email", "alex");
    fill("Password", "correct horse battery");

    fireEvent.click(screen.getByRole("button", { name: "Log in" }));

    await waitFor(() => expect(replace).toHaveBeenCalledWith("/settings"));
    const login = calls.find((c) => c.url.endsWith("/api/auth/login"))!;
    expect(JSON.parse(String(login.init.body))).toEqual({
      login: "alex",
      password: "correct horse battery",
    });
    expect(login.init.credentials).toBe("include");
    expect(tokenStore.get()).toBe("token-1");
  });

  it.each([
    "next=//evil.example/x",
    "next=/%09/evil.example",
    "next=/%0a/evil.example",
    "next=/%0d/evil.example",
    "next=/%5Cevil.example",
    "next=/%5C/evil.example",
    "next=https://evil.example/",
  ])("ignores an off-site ?%s", async (query) => {
    search = new URLSearchParams(query);
    stubFetch({
      "/api/auth/refresh": [loggedOut()],
      "/api/auth/login": [json(session("token-1"))],
    });
    render(<LoginForm />, { wrapper });

    fireEvent.click(screen.getByRole("button", { name: "Log in" }));

    await waitFor(() => expect(replace).toHaveBeenCalledWith("/"));
  });
});

describe("SignupForm", () => {
  it("maps validation errors and 409s to fields", async () => {
    stubFetch({
      "/api/auth/refresh": [loggedOut()],
      "/api/auth/signup": [
        problem(400, "VALIDATION_FAILED", "One or more fields are invalid.", [
          { field: "username", message: "is reserved" },
          { field: "password", message: "is too common" },
        ]),
        problem(409, "EMAIL_TAKEN", "That email is already registered."),
      ],
    });
    render(<SignupForm />, { wrapper });

    fireEvent.click(screen.getByRole("button", { name: "Create account" }));
    expect(await screen.findByText("is reserved")).toBeTruthy();
    expect(screen.getByText("is too common")).toBeTruthy();

    fireEvent.click(screen.getByRole("button", { name: "Create account" }));
    expect(await screen.findByText("That email is already registered.")).toBeTruthy();
    expect(screen.getByLabelText("Email").getAttribute("aria-invalid")).toBe("true");
  });
});
