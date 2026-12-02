"use client";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useId, useState, type FormEvent } from "react";
import { toast } from "sonner";

import { TextField } from "@/components/TextField";
import { Button } from "@/components/ui/button";
import { Textarea } from "@/components/ui/textarea";
import { errorMessage, fieldErrors } from "@/lib/api/errors";
import type { Me } from "@/lib/api/types";
import { useSession } from "@/lib/auth/useSession";
import { cn } from "@/lib/utils";

import { updateMe } from "./api";

const BIO_MAX = 280;

/** Display name + bio form (`PATCH /api/me`). */
export function ProfileSection({ user }: { user: Me }) {
  const { setUser } = useSession();
  const queryClient = useQueryClient();
  const bioId = useId();
  const [displayName, setDisplayName] = useState(user.displayName);
  const [bio, setBio] = useState(user.bio);
  const [errors, setErrors] = useState<Record<string, string>>({});

  const mutation = useMutation({
    mutationFn: updateMe,
    onSuccess: (me) => {
      setUser(me);
      setErrors({});
      void queryClient.invalidateQueries({ queryKey: ["profile", me.username] });
      toast("Profile saved");
    },
    onError: (error) => {
      const byField = fieldErrors(error);
      setErrors(byField);
      if (Object.keys(byField).length === 0) toast.error(errorMessage(error));
    },
  });

  function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    mutation.mutate({ displayName, bio });
  }

  const bioLength = [...bio].length;

  return (
    <section className="py-6">
      <h2 className="text-title">Profile</h2>
      <form
        className="mt-4 grid max-w-prose gap-4"
        onSubmit={onSubmit}
        aria-busy={mutation.isPending}
        noValidate
      >
        <TextField
          label="Display name"
          name="displayName"
          autoComplete="name"
          maxLength={50}
          value={displayName}
          error={errors.displayName}
          onChange={(e) => setDisplayName(e.target.value)}
        />
        <div className="grid gap-1">
          <label htmlFor={bioId} className="text-small font-medium">
            Bio
          </label>
          <Textarea
            id={bioId}
            name="bio"
            value={bio}
            aria-invalid={errors.bio ? true : undefined}
            aria-describedby={`${bioId}-count`}
            onChange={(e) => setBio(e.target.value)}
          />
          <div className="flex justify-between gap-2">
            <p className="text-small text-destructive">{errors.bio ?? ""}</p>
            <p
              id={`${bioId}-count`}
              className={cn(
                "text-caption tabular-nums",
                bioLength > BIO_MAX ? "text-destructive" : "text-fg-tertiary",
              )}
            >
              {bioLength}/{BIO_MAX}
            </p>
          </div>
        </div>
        <div>
          <Button type="submit" variant="primary" disabled={mutation.isPending}>
            {mutation.isPending ? "Saving…" : "Save"}
          </Button>
        </div>
      </form>
    </section>
  );
}
