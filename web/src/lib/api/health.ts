import { queryOptions } from "@tanstack/react-query";

import { apiFetch } from "./client";

export interface Health {
  status: string;
  version: string;
  commit: string;
}

export function getHealth(): Promise<Health> {
  return apiFetch<Health>("/api/health");
}

export const healthQueryOptions = queryOptions({
  queryKey: ["health"],
  queryFn: getHealth,
  retry: false,
});
