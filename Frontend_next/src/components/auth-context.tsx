"use client";
import { createContext, useCallback, useContext, useEffect, useRef, useState, useSyncExternalStore, type ReactNode } from "react";
import {clearDraftTransfers} from "@/lib/chat";
import {AUTH_EXPIRY_KEY, loginExpiresAt, storedExpiresAt} from "@/lib/auth-expiry";
import { getCurrentUser, type CurrentUser, type LoginResult } from "@/lib/signup";

type Auth = { user: CurrentUser | null; loadingUser: boolean; onLogin: (result: LoginResult) => void; logout: () => void };
const AuthContext = createContext<Auth | null>(null);
export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<CurrentUser | null>(null);
  const [loadingUser, setLoadingUser] = useState(true);
  const active = useRef<AbortController | null>(null);
  const expiryTimer = useRef<number | undefined>(undefined);

  const stopExpiryTimer = useCallback(() => {
    window.clearTimeout(expiryTimer.current);
    expiryTimer.current = undefined;
  }, []);

  const clearSession = useCallback(() => {
    stopExpiryTimer();
    active.current?.abort();
    clearDraftTransfers();
    for (const key of ["accessToken", AUTH_EXPIRY_KEY, "chat:firstQuestion", "aiDraft"]) sessionStorage.removeItem(key);
  }, [stopExpiryTimer]);

  const expireSession = useCallback(() => {
    clearSession();
    window.location.replace("/");
  }, [clearSession]);

  const watchExpiry = useCallback(function checkExpiry(): boolean {
    stopExpiryTimer();
    const token = sessionStorage.getItem("accessToken");
    if (!token) {
      sessionStorage.removeItem(AUTH_EXPIRY_KEY);
      return false;
    }
    const deadline = storedExpiresAt(token, sessionStorage.getItem(AUTH_EXPIRY_KEY));
    if (deadline === null || deadline <= Date.now()) {
      expireSession();
      return true;
    }
    // Keep an absolute deadline: refreshes and route changes never renew it.
    sessionStorage.setItem(AUTH_EXPIRY_KEY, String(deadline));
    expiryTimer.current = window.setTimeout(checkExpiry, Math.min(deadline - Date.now(), 2147483647));
    return false;
  }, [expireSession, stopExpiryTimer]);

  const load = useCallback((token: string | null) => {
    active.current?.abort();
    const controller = new AbortController();
    active.current = controller;
    const lookup = token ? getCurrentUser(controller.signal) : Promise.resolve(null);
    lookup.then(value => {
      if (!controller.signal.aborted && sessionStorage.getItem("accessToken") === token) setUser(value);
    }).catch(() => {
      if (controller.signal.aborted) return;
      // /me already removes the rejected token on a 401.
      if (token && !sessionStorage.getItem("accessToken")) {
        expireSession();
        return;
      }
      setUser(null);
    }).finally(() => {
      if (!controller.signal.aborted) setLoadingUser(false);
    });
  }, [expireSession]);

  useEffect(() => {
    if (!watchExpiry()) load(sessionStorage.getItem("accessToken"));
    // Background tabs and sleep can delay browser timers.
    const recheck = () => { watchExpiry(); };
    document.addEventListener("visibilitychange", recheck);
    window.addEventListener("focus", recheck);
    window.addEventListener("pageshow", recheck);
    return () => {
      active.current?.abort();
      stopExpiryTimer();
      document.removeEventListener("visibilitychange", recheck);
      window.removeEventListener("focus", recheck);
      window.removeEventListener("pageshow", recheck);
    };
  }, [load, stopExpiryTimer, watchExpiry]);

  function logout() {
    clearSession();
    setUser(null);
    setLoadingUser(false);
  }
  function onLogin(result: LoginResult) {
    clearDraftTransfers();
    sessionStorage.setItem("accessToken", result.accessToken);
    const deadline = loginExpiresAt(result.accessToken, result.accessTokenExpirationTime);
    sessionStorage.removeItem(AUTH_EXPIRY_KEY);
    if (deadline !== null) sessionStorage.setItem(AUTH_EXPIRY_KEY, String(deadline));
    setUser(null);
    setLoadingUser(true);
    if (!watchExpiry()) load(result.accessToken);
  }
  return <AuthContext.Provider value={{ user, loadingUser, onLogin, logout }}>{children}</AuthContext.Provider>;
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
