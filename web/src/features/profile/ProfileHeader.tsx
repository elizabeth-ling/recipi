import { Avatar } from "@/components/Avatar";
import type { Profile } from "@/lib/api/types";

/** Profile header (M02: name, @username, bio). Counts and Follow arrive in M07. */
export function ProfileHeader({ profile }: { profile: Profile }) {
  const { user } = profile;
  return (
    <header className="flex items-start gap-4">
      <Avatar name={user.displayName} src={user.avatarUrl} size={56} />
      <div className="min-w-0">
        <h1 className="text-display break-words">{user.displayName}</h1>
        <p className="text-small text-fg-tertiary">@{user.username}</p>
        {user.bio ? (
          <p className="mt-2 max-w-prose text-body whitespace-pre-line text-fg-secondary">
            {user.bio}
          </p>
        ) : null}
      </div>
    </header>
  );
}
