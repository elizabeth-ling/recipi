"use client";
import { useContext } from "react";

import { SessionContext, type SessionContextValue } from "./AuthProvider";

export function useSession(): SessionContextValue {
  const session = useContext(SessionContext);
  if (!session) throw new Error("useSession must be used inside <AuthProvider>");
  return session;
}
