"use client";
import Link from "next/link";
import { useState, type FormEvent } from "react";

import { TextField } from "@/components/TextField";
import { Button } from "@/components/ui/button";
import { errorMessage, fieldErrors } from "@/lib/api/errors";
import { useSession } from "@/lib/auth/useSession";

import { useRedirectWhenAuthenticated } from "./useRedirectWhenAuthenticated";

export function LoginForm() {
  const { login } = useSession();
  const next = useRedirectWhenAuthenticated();
  const [values, setValues] = useState({ login: "", password: "" });
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  async function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setSubmitting(true);
    setErrors({});
    setFormError(null);
    try {
      await login(values);
      // useRedirectWhenAuthenticated navigates to `next`.
    } catch (error) {
      const byField = fieldErrors(error);
      setErrors(byField);
      if (Object.keys(byField).length === 0) setFormError(errorMessage(error));
      setSubmitting(false);
    }
  }

  const signupHref = next === "/" ? "/signup" : `/signup?next=${encodeURIComponent(next)}`;

  return (
    <>
      <h1 className="text-display">Log in</h1>
      <form className="mt-8 grid gap-4" onSubmit={onSubmit} aria-busy={submitting} noValidate>
        <TextField
          label="Username or email"
          name="login"
          autoComplete="username"
          required
          value={values.login}
          error={errors.login}
          onChange={(e) => setValues((v) => ({ ...v, login: e.target.value }))}
        />
        <TextField
          label="Password"
          name="password"
          type="password"
          autoComplete="current-password"
          required
          value={values.password}
          error={errors.password}
          onChange={(e) => setValues((v) => ({ ...v, password: e.target.value }))}
        />
        {formError ? (
          <p role="alert" className="text-small text-destructive">
            {formError}
          </p>
        ) : null}
        <Button type="submit" variant="primary" disabled={submitting}>
          {submitting ? "Logging in…" : "Log in"}
        </Button>
      </form>
      <p className="mt-6 text-small text-fg-secondary">
        New to Recipi?{" "}
        <Link href={signupHref} className="link">
          Create an account
        </Link>
      </p>
    </>
  );
}
