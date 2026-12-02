"use client";
import { useQuery } from "@tanstack/react-query";
import { useParams } from "next/navigation";

import { profileQueryOptions } from "@/features/profile/api";
import { ProfileHeader } from "@/features/profile/ProfileHeader";
import { ApiError, errorMessage } from "@/lib/api/errors";

export default function ProfilePage() {
  const { username } = useParams<{ username: string }>();
  const profile = useQuery(profileQueryOptions(username));

  return (
    <main className="mx-auto max-w-content px-6 pt-12 pb-12">
      {profile.data ? (
        <ProfileHeader profile={profile.data} />
      ) : profile.isPending ? (
        <div aria-busy="true" className="h-14 w-64 rounded-md bg-muted" />
      ) : profile.error instanceof ApiError && profile.error.status === 404 ? (
        <div>
          <h1 className="text-title">No one here</h1>
          <p className="mt-1 text-body text-fg-secondary">There’s no user called @{username}.</p>
        </div>
      ) : (
        <p role="alert" className="text-small text-destructive">
          {errorMessage(profile.error)}
        </p>
      )}
      {/* TODO(M06/M04/M08): Ranked · To make · Posts tabs. */}
    </main>
  );
}
