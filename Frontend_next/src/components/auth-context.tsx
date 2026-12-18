"use client";
import { createContext, useContext, useEffect, useRef, useState, useSyncExternalStore, type ReactNode } from "react";
import {clearDraftTransfers} from "@/lib/chat";
import { getCurrentUser, type CurrentUser, type LoginResult } from "@/lib/signup";

type Auth = { user: CurrentUser | null; loadingUser: boolean; onLogin: (result: LoginResult) => void; logout: () => void };
const AuthContext = createContext<Auth | null>(null);
export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<CurrentUser | null>(null);
  const [loadingUser, setLoadingUser] = useState(true);
  const active = useRef<AbortController | null>(null);
  function load(token: string) {
    active.current?.abort();
    const controller = new AbortController();
    active.current = controller;
    setLoadingUser(true);
    getCurrentUser(controller.signal).then(value => {
      if (!controller.signal.aborted && sessionStorage.getItem("accessToken") === token) setUser(value);
    }).catch(() => {
      if (!controller.signal.aborted) setUser(null);
    }).finally(() => {
      if (!controller.signal.aborted) setLoadingUser(false);
    });
  }
  useEffect(() => {
    const token = sessionStorage.getItem("accessToken");
    if (token) load(token); else setLoadingUser(false);
    return () => active.current?.abort();
  }, []);
  function logout() {
    active.current?.abort();
    clearDraftTransfers();
    for (const key of ["accessToken", "chat:firstQuestion", "aiDraft"]) sessionStorage.removeItem(key);
    setUser(null);
    setLoadingUser(false);
  }
  return <AuthContext.Provider value={{ user, loadingUser, onLogin: result => {clearDraftTransfers();setUser(null);load(result.accessToken);}, logout }}>{children}</AuthContext.Provider>;
}
const subscribeHydration = () => () => {};
const clientSnapshot = () => true;
const serverSnapshot = () => false;

export function useAuth() {
  const hydrated = useSyncExternalStore(subscribeHydration, clientSnapshot, serverSnapshot);
  const auth = useContext(AuthContext);
  if (!auth) throw new Error("AuthProvider is required");
  return hydrated ? auth : { ...auth, user: null, loadingUser: true };
}
