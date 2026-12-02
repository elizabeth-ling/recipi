"use client";
import { ProfileSection } from "@/features/settings/ProfileSection";
import { useSession } from "@/lib/auth/useSession";

export default function SettingsPage() {
  const { user } = useSession();
  return (
    <main className="mx-auto max-w-content-narrow px-6 pt-12 pb-12">
      <h1 className="text-display">Settings</h1>
      {/* TODO(M03): avatar section. TODO(M05): connected extensions. */}
      <div className="mt-4 divide-y divide-border">
        {user ? <ProfileSection user={user} /> : null}
      </div>
    </main>
  );
}
