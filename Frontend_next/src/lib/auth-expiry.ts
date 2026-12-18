export const AUTH_EXPIRY_KEY = "accessTokenExpiresAt";

// Decode the deadline only for UI scheduling. The backend verifies the JWT.
export function jwtExpiresAt(token: string): number | null {
  try {
    const encoded = token.split(".")[1].replace(/-/g, "+").replace(/_/g, "/");
    const { exp } = JSON.parse(atob(encoded));
    return typeof exp === "number" && Number.isSafeInteger(exp * 1000) && exp > 0
      ? exp * 1000 : null;
  } catch {
    return null;
  }
}

function earliest(a: number | null, b: number | null): number | null {
  return a === null ? b : b === null ? a : Math.min(a, b);
}

// The login API supplies the token lifetime in milliseconds.
export function loginExpiresAt(token: string, lifetime: number, now = Date.now()): number | null {
  const deadline = Number.isFinite(lifetime) && lifetime > 0 && Number.isSafeInteger(now + lifetime)
    ? now + lifetime : null;
  return earliest(deadline, jwtExpiresAt(token));
}

export function storedExpiresAt(token: string, stored: string | null): number | null {
  const timestamp = Number(stored);
  const deadline = Number.isSafeInteger(timestamp) && timestamp > 0 ? timestamp : null;
  return earliest(deadline, jwtExpiresAt(token));
}
