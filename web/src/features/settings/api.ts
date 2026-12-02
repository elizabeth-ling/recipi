import { apiFetch } from "@/lib/api/client";
import type { Me, UpdateMeRequest } from "@/lib/api/types";

export function updateMe(body: UpdateMeRequest): Promise<Me> {
  return apiFetch<Me>("/api/me", { method: "PATCH", json: body });
}
