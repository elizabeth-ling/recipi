"use client";
import Link from "next/link";
import { useState, type FormEvent } from "react";

import { TextField } from "@/components/TextField";
import { Button } from "@/components/ui/button";
import { errorMessage, fieldErrors } from "@/lib/api/errors";
import { ApiError } from "@/lib/api/errors";
import { useSession } from "@/lib/auth/useSession";

import { useRedirectWhenAuthenticated } from "./useRedirectWhenAuthenticated";

const EMPTY = { email: "", username: "", displayName: "", password: "" };
type Field = keyof typeof EMPTY;

export function SignupForm() {
  const { signup } = useSession();
  const next = useRedirectWhenAuthenticated();
  const [values, setValues] = useState(EMPTY);
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  async function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setSubmitting(true);
    setErrors({});
    setFormError(null);
    try {
      await signup(values);
    } catch (error) {
      const byField = fieldErrors(error);
      // 409s name the field in `code`, not in `errors`.
      if (error instanceof ApiError && error.code === "EMAIL_TAKEN") {
        byField.email = errorMessage(error);
      } else if (error instanceof ApiError && error.code === "USERNAME_TAKEN") {
        byField.username = errorMessage(error);
      }
      setErrors(byField);
      if (Object.keys(byField).length === 0) setFormError(errorMessage(error));
      setSubmitting(false);
    }
  }

  const field = (name: Field) => ({
    name,
    value: values[name],
    error: errors[name],
    onChange: (e: { target: { value: string } }) =>
      setValues((v) => ({ ...v, [name]: e.target.value })),
  });

  const loginHref = next === "/" ? "/login" : `/login?next=${encodeURIComponent(next)}`;

  return (
    <>
      <h1 className="text-display">Sign up</h1>
      <form className="mt-8 grid gap-4" onSubmit={onSubmit} aria-busy={submitting} noValidate>
        <TextField label="Email" type="email" autoComplete="email" required {...field("email")} />
        <TextField
          label="Username"
          autoComplete="username"
          autoCapitalize="none"
          spellCheck={false}
          required
          {...field("username")}
        />
        <TextField label="Display name" autoComplete="name" required {...field("displayName")} />
        <TextField
          label="Password"
          type="password"
          autoComplete="new-password"
          required
          {...field("password")}
        />
        {formError ? (
          <p role="alert" className="text-small text-destructive">
            {formError}
          </p>
        ) : null}
        <Button type="submit" variant="primary" disabled={submitting}>
          {submitting ? "Creating account…" : "Create account"}
        </Button>
      </form>
      <p className="mt-6 text-small text-fg-secondary">
        Already have an account?{" "}
        <Link href={loginHref} className="link">
          Log in
        </Link>
      </p>
    </>
  );
}
