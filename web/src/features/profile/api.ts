import { queryOptions } from "@tanstack/react-query";

import { apiFetch } from "@/lib/api/client";
import type { Profile } from "@/lib/api/types";

export function getProfile(username: string): Promise<Profile> {
  return apiFetch<Profile>(`/api/users/${encodeURIComponent(username)}`);
}

export function profileQueryOptions(username: string) {
  return queryOptions({
    queryKey: ["profile", username.toLowerCase()],
    queryFn: () => getProfile(username),
    retry: false,
  });
}
