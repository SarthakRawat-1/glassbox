import { AuthResponse } from "@/lib/api";

export function persistAuth(auth: AuthResponse) {
  window.localStorage.setItem("glassbox.token", auth.token);
  window.localStorage.setItem("glassbox.email", auth.email);
  window.localStorage.setItem("glassbox.displayName", auth.displayName);
  window.localStorage.setItem("glassbox.userId", auth.userId);
  window.localStorage.setItem("glassbox.role", auth.role);
  window.localStorage.setItem("glassbox.actorId", auth.email);
}

export function clearAuth() {
  ["glassbox.token", "glassbox.email", "glassbox.displayName", "glassbox.userId", "glassbox.role"].forEach((key) => {
    window.localStorage.removeItem(key);
  });
}

export function readAuth(): AuthResponse | null {
  if (typeof window === "undefined") {
    return null;
  }
  const token = window.localStorage.getItem("glassbox.token");
  const email = window.localStorage.getItem("glassbox.email");
  const displayName = window.localStorage.getItem("glassbox.displayName");
  const userId = window.localStorage.getItem("glassbox.userId");
  const role = window.localStorage.getItem("glassbox.role");
  return token && email && displayName && userId && role ? { token, email, displayName, userId, role } : null;
}
