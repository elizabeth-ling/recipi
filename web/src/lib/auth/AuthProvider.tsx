"use client";
import { useQueryClient } from "@tanstack/react-query";
import {
  createContext,
  useCallback,
  useEffect,
  useMemo,
  useRef,
  useState,
  type ReactNode,
} from "react";

import { loginRequest, logoutRequest, signupRequest } from "@/features/auth/api";
import { refreshSession, setSessionListener } from "@/lib/api/client";
import type { AuthResponse, LoginRequest, Me, SignupRequest } from "@/lib/api/types";

import { tokenStore } from "./tokenStore";

export type SessionStatus = "loading" | "authenticated" | "unauthenticated";

/** Why the session ended: the user logged out, or it couldn't be refreshed. */
export type EndReason = "logout" | "expired" | null;

export interface SessionContextValue {
  status: SessionStatus;
  user: Me | null;
  endReason: EndReason;
  login(body: LoginRequest): Promise<Me>;
  signup(body: SignupRequest): Promise<Me>;
  logout(): Promise<void>;
  /** Replace the cached user after PATCH /api/me. */
  setUser(user: Me): void;
}

export const SessionContext = createContext<SessionContextValue | null>(null);

/**
 * Holds the session: access token in memory (tokenStore), the current user in
 * state. On mount it calls POST /api/auth/refresh so a reload keeps you logged in.
 */
export function AuthProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient();
  const [status, setStatus] = useState<SessionStatus>("loading");
  const [user, setUserState] = useState<Me | null>(null);
  const [endReason, setEndReason] = useState<EndReason>(null);
  // Bumped on every session change, so a slow mount-time refresh can't undo a
  // login or logout that happened while it was in flight.
  const version = useRef(0);

  const accept = useCallback((session: AuthResponse) => {
    version.current += 1;
    tokenStore.set(session.accessToken);
    setUserState(session.user);
    setEndReason(null);
    setStatus("authenticated");
    return session.user;
  }, []);

  const end = useCallback((reason: EndReason = "expired") => {
    version.current += 1;
    tokenStore.clear();
    setUserState(null);
    setEndReason(reason);
    setStatus("unauthenticated");
  }, []);

  useEffect(() => {
    setSessionListener((session) => (session ? accept(session) : end()));
    return () => setSessionListener(null);
  }, [accept, end]);

  useEffect(() => {
    let active = true;
    const started = version.current;
    const current = () => active && version.current === started;
    refreshSession()
      .then((session) => {
        if (current()) accept(session);
      })
      .catch(() => {
        // Any failure (no cookie, revoked, API down) means "not logged in".
        if (current()) end(null);
      });
    return () => {
      active = false;
    };
  }, [accept, end]);

  const login = useCallback(
    async (body: LoginRequest) => accept(await loginRequest(body)),
    [accept],
  );
  const signup = useCallback(
    async (body: SignupRequest) => accept(await signupRequest(body)),
    [accept],
  );
  const logout = useCallback(async () => {
    try {
      await logoutRequest();
    } finally {
      end("logout");
      queryClient.clear();
    }
  }, [end, queryClient]);
  const setUser = useCallback((next: Me) => setUserState(next), []);

  const value = useMemo(
    () => ({ status, user, endReason, login, signup, logout, setUser }),
    [status, user, endReason, login, signup, logout, setUser],
  );
  return <SessionContext.Provider value={value}>{children}</SessionContext.Provider>;
}
