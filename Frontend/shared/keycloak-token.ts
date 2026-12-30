/** Keycloak token helpers without Angular, so they run in plain Node tests too. */
export type UserRole = 'REPORTER' | 'VOLUNTEER' | 'OFFICER' | 'ADMIN';
export interface AuthUser { id: string; name: string; email: string; role: UserRole; }
export interface StoredSession {
  accessToken: string; refreshToken: string; idToken: string;
  expiresAt: number; refreshExpiresAt: number; user: AuthUser;
}
export interface TokenAnswer { access_token: string; refresh_token?: string; id_token?: string; expires_in: number; refresh_expires_in?: number; }

export const KEYCLOAK_PORT = 8180;
export const KEYCLOAK_REALM = 'reverde';
export const KEYCLOAK_CLIENT = 'reverde-app';
export const STORAGE_KEY = 'reverde.session';
export const PENDING_KEY = 'reverde.login';
/** Gateway routes that may need the login token; the gateway controls public reads and protected writes. */
export const TOKEN_PATHS = /^\/(incidents|recovery|fire-risk|forests|volunteers|resources)\//;
export const ROLE_ORDER: UserRole[] = ['ADMIN', 'OFFICER', 'VOLUNTEER', 'REPORTER'];

export const ROLE_LABELS: Record<UserRole, string> = { REPORTER: 'Reporter', VOLUNTEER: 'Volunteer', OFFICER: 'Officer', ADMIN: 'Administrator' };

/** The claims of a JWT, without checking it (the gateway checks the signature; the app only reads who is signed in). */
export function jwtClaims(token: string): Record<string, unknown> | null {
  const part = token.split('.')[1];
  if (!part) return null;
  try {
    const base64 = part.replace(/-/g, '+').replace(/_/g, '/').padEnd(Math.ceil(part.length / 4) * 4, '=');
    const bytes = Uint8Array.from(atob(base64), c => c.charCodeAt(0));
    const value = JSON.parse(new TextDecoder().decode(bytes));
    return value && typeof value === 'object' ? value : null;
  } catch { return null; }
}

/** Who a Keycloak access token belongs to; the strongest realm role wins, and none of ours means REPORTER. */
export function userFromToken(token: string): AuthUser | null {
  const claims = jwtClaims(token);
  if (!claims || typeof claims['sub'] !== 'string' || !claims['sub']) return null;
  const access = claims['realm_access'] as { roles?: unknown } | undefined;
  const roles = Array.isArray(access?.roles) ? access!.roles as unknown[] : [];
  const role = ROLE_ORDER.find(r => roles.includes(r)) ?? 'REPORTER';
  const text = (key: string) => typeof claims[key] === 'string' ? (claims[key] as string).trim() : '';
  return { id: claims['sub'], name: text('name') || text('preferred_username') || text('email'), email: text('email'), role };
}

/** True when the session can still be used: its refresh token (or, without one, its access token) has not expired. */
export function sessionValid(value: unknown, now = Date.now()): value is StoredSession {
  if (!value || typeof value !== 'object') return false;
  const s = value as Partial<StoredSession>;
  return typeof s.accessToken === 'string' && s.accessToken.split('.').length === 3
    && typeof s.refreshToken === 'string' && typeof s.expiresAt === 'number' && typeof s.refreshExpiresAt === 'number'
    && Math.max(s.refreshExpiresAt, s.expiresAt) > now
    && !!s.user && typeof s.user.id === 'string' && ROLE_ORDER.includes(s.user.role as UserRole);
}

/** Keycloak's address: same machine as the gateway (localhost, 10.0.2.2 on the Android emulator, the PC on Wi-Fi). */
export function keycloakBase(gatewayBase: string, page: { protocol: string; hostname: string } = globalThis.location): string {
  let protocol = page?.protocol || 'http:', host = page?.hostname || 'localhost';
  if (gatewayBase) {
    try { const url = new URL(gatewayBase); protocol = url.protocol; host = url.hostname; } catch { /* keep the page's host */ }
  }
  // Keep "localhost" as it is: this address becomes the token's issuer, and Recovery only accepts http://localhost:8180.
  if (host.includes(':') && !host.startsWith('[')) host = `[${host}]`;
  return `${protocol}//${host}:${KEYCLOAK_PORT}`;
}

