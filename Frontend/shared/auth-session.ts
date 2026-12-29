import { Injectable, computed, inject, signal } from '@angular/core';
import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { tap } from 'rxjs';
import { GatewayApi } from './api';

/**
 * Login with Keycloak (realm "reverde", public client "reverde-app"), Authorization Code flow with PKCE:
 * the app sends the user to Keycloak's sign-in or sign-up page, Keycloak sends them back with a one-time code,
 * and the app exchanges it for tokens. Passwords are only ever typed on Keycloak's page, never in the app.
 * Roles are Keycloak realm roles: REPORTER (every new account), OFFICER and ADMIN (given by an admin in Keycloak).
 */
import {
  AuthUser, KEYCLOAK_CLIENT, KEYCLOAK_REALM, PENDING_KEY, STORAGE_KEY, StoredSession, TOKEN_PATHS, TokenAnswer,
  keycloakBase, sessionValid, userFromToken
} from './keycloak-token';
export * from './keycloak-token';

function randomText(bytes = 32): string {
  const values = crypto.getRandomValues(new Uint8Array(bytes));
  return btoa(String.fromCharCode(...values)).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}

async function pkceChallenge(verifier: string): Promise<string> {
  if (!globalThis.crypto?.subtle) throw new Error('Signing in needs a secure page: open the app on localhost (or https).');
  const digest = await crypto.subtle.digest('SHA-256', new TextEncoder().encode(verifier));
  return btoa(String.fromCharCode(...new Uint8Array(digest))).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}

class RefusedError extends Error {}

/** Who is signed in on this device, and the round trips to Keycloak. */
@Injectable({ providedIn: 'root' })
export class AuthSession {
  private readonly gateway = inject(GatewayApi);
  private readonly session = signal<StoredSession | null>(this.restore());
  private refreshTimer?: ReturnType<typeof setTimeout>;

  readonly user = computed(() => this.session()?.user ?? null);
  readonly token = computed(() => this.session()?.accessToken ?? null);
  /** Officers and admins review reports: verify, close, delete, damage assessments, re-analysis, fire risk. */
  readonly canReview = computed(() => this.user()?.role === 'OFFICER' || this.user()?.role === 'ADMIN');
  readonly isAdmin = computed(() => this.user()?.role === 'ADMIN');
  readonly canContribute = computed(() => this.user() !== null);
  readonly canManageForest = computed(() => this.canReview());
  /** Set when the session ended on its own (expired or refused), or the sign-in failed, to explain the login screen. */
  readonly endedReason = signal('');
  readonly busy = signal(false);
  /** Coming back with the browser's Back button restores the page as it was: do not stay on "Please wait…". */
  private readonly pageShown = globalThis.addEventListener?.('pageshow', (event: PageTransitionEvent) => { if (event.persisted) this.busy.set(false); });

  /** Keycloak pages: account (name, password) for everyone, the realm's user management for admins. */
  accountUrl() { return `${this.base()}/realms/${KEYCLOAK_REALM}/account`; }
  accountsAdminUrl() { return `${this.base()}/admin/${KEYCLOAK_REALM}/console/#/${KEYCLOAK_REALM}/users`; }

  /** Runs once at app start: finishes a sign-in Keycloak just sent back, and keeps a stored session fresh. */
  async init() {
    const params = new URLSearchParams(globalThis.location?.search ?? '');
    if (params.has('state') && (params.has('code') || params.has('error') || params.get('state') === 'signed-out')) await this.finishLogin(params);
    else if (this.session()) this.scheduleRefresh(this.session()!.expiresAt <= Date.now() + 30_000 ? 0 : undefined);
  }

  login() { return this.startLogin('auth'); }
  /** Keycloak's sign-up page; new accounts get the REPORTER role. */
  register() { return this.startLogin('registrations'); }

  /** Signs out on this device; when the user asked for it, also ends the Keycloak session (single sign-out). */
  logout(reason = '') {
    const ended = this.session();
    this.clear(reason);
    if (!reason && ended?.idToken && globalThis.location) {
      this.remember({ returnTo: globalThis.location.hash || '#incidents', state: 'signed-out' });
      const url = new URL(this.endpoint('logout'));
      url.searchParams.set('client_id', KEYCLOAK_CLIENT);
      url.searchParams.set('id_token_hint', ended.idToken);
      url.searchParams.set('post_logout_redirect_uri', this.redirectUri());
      url.searchParams.set('state', 'signed-out');
      globalThis.location.assign(url.toString());
    }
  }

  /** The app part to reopen after coming back from Keycloak (the mobile app's tab), once. */
  takeReturn(): string {
    try {
      const value = sessionStorage.getItem('reverde.return') ?? '';
      sessionStorage.removeItem('reverde.return');
      return value;
    } catch { return ''; }
  }

  private base() { return keycloakBase(this.gateway.base()); }
  private endpoint(name: 'auth' | 'registrations' | 'logout') {
    return `${this.base()}/realms/${KEYCLOAK_REALM}/protocol/openid-connect/${name}`;
  }
  /** Fails fast with a clear message when Keycloak is not running, instead of leaving the user on a dead page. */
  private async checkReachable() {
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), 5000);
    try {
      const answer = await fetch(`${this.base()}/realms/${KEYCLOAK_REALM}/.well-known/openid-configuration`, { signal: controller.signal });
      if (answer.status === 404) throw new Error('Keycloak is running but has no "reverde" realm. Restart it with docker compose up -d keycloak.');
      if (!answer.ok) throw new Error('The login server (Keycloak) had a problem. Please try again.');
    } catch (e) {
      if (e instanceof Error && !(e instanceof TypeError) && e.name !== 'AbortError') throw e;
      throw new Error(`The login server (Keycloak) is not running at ${this.base()}. Start Docker Desktop, then run: docker compose up -d keycloak (in Backend).`);
    } finally { clearTimeout(timer); }
  }
  private redirectUri() { return `${globalThis.location.origin}${globalThis.location.pathname}`; }

  private async startLogin(page: 'auth' | 'registrations') {
    this.busy.set(true);
    try {
      const verifier = randomText(48), state = randomText(16);
      const challenge = await pkceChallenge(verifier);
      await this.checkReachable();
      this.remember({ verifier, state, redirectUri: this.redirectUri(), returnTo: globalThis.location.hash || '#incidents', base: this.base() });
      const url = new URL(this.endpoint(page));
      for (const [key, value] of Object.entries({
        client_id: KEYCLOAK_CLIENT, redirect_uri: this.redirectUri(), response_type: 'code', scope: 'openid profile email',
        state, code_challenge: challenge, code_challenge_method: 'S256'
      })) url.searchParams.set(key, value);
      globalThis.location.assign(url.toString());
    } catch (e) {
      this.endedReason.set(e instanceof Error ? e.message : 'Signing in could not start.');
      this.busy.set(false);
    }
  }

  private async finishLogin(params: URLSearchParams) {
    const pending = this.recall();
    // Remove code and state from the address bar, and put back the page the user was on.
    globalThis.history?.replaceState(null, '', `${globalThis.location.pathname}${pending?.returnTo ?? ''}`);
    try { sessionStorage.removeItem(PENDING_KEY); } catch { /* storage unavailable */ }
    if (params.get('state') === 'signed-out') { this.keepReturn(pending?.returnTo); return; }
    if (!pending || !pending.verifier || params.get('state') !== pending.state) {
      this.endedReason.set('That sign-in link was not started here or was already used. Please sign in again.');
      return;
    }
    if (params.has('error')) {
      this.endedReason.set(params.get('error') === 'access_denied' ? 'Sign-in was cancelled.' : 'Keycloak could not sign you in. Please try again.');
      return;
    }
    this.busy.set(true);
    try {
      this.save(await this.tokenCall(pending.base ?? this.base(), {
        grant_type: 'authorization_code', code: params.get('code') ?? '', redirect_uri: pending.redirectUri,
        code_verifier: pending.verifier, client_id: KEYCLOAK_CLIENT
      }));
      this.keepReturn(pending.returnTo);
    } catch (e) {
      this.endedReason.set(e instanceof Error ? e.message : 'Sign-in failed. Please try again.');
    } finally { this.busy.set(false); }
  }

  private keepReturn(returnTo?: string) {
    try { if (returnTo) sessionStorage.setItem('reverde.return', returnTo.replace(/^#/, '')); } catch { /* ignore */ }
  }

  private async refresh() {
    const current = this.session();
    if (!current) return;
    try {
      this.save(await this.tokenCall(this.base(), { grant_type: 'refresh_token', refresh_token: current.refreshToken, client_id: KEYCLOAK_CLIENT }));
    } catch (e) {
      if (e instanceof RefusedError || current.refreshExpiresAt <= Date.now()) this.clear('Your session expired. Please sign in again.');
      else this.scheduleRefresh(30_000); // Keycloak unreachable for now: try again shortly
    }
  }

  private async tokenCall(base: string, form: Record<string, string>): Promise<StoredSession> {
    let response: Response;
    try {
      response = await fetch(`${base}/realms/${KEYCLOAK_REALM}/protocol/openid-connect/token`, {
        method: 'POST', headers: { 'Content-Type': 'application/x-www-form-urlencoded' }, body: new URLSearchParams(form)
      });
    } catch { throw new Error(`Cannot reach the login server (Keycloak) at ${base}. Start it and try again.`); }
    if (response.status === 400 || response.status === 401) throw new RefusedError('Keycloak refused the sign-in. Please sign in again.');
    if (!response.ok) throw new Error('The login server (Keycloak) had a problem. Please try again.');
    const answer = await response.json() as TokenAnswer;
    const user = userFromToken(answer.access_token);
    if (!user || !answer.refresh_token) throw new Error('The login answer was not understood. Please try again.');
    const now = Date.now();
    return {
      accessToken: answer.access_token, refreshToken: answer.refresh_token,
      idToken: answer.id_token ?? this.session()?.idToken ?? '',
      expiresAt: now + answer.expires_in * 1000, refreshExpiresAt: now + (answer.refresh_expires_in ?? answer.expires_in) * 1000, user
    };
  }

  private save(value: StoredSession) {
    if (!sessionValid(value)) throw new Error('The login answer was not understood. Please try again.');
    this.endedReason.set('');
    this.session.set(value);
    try { localStorage.setItem(STORAGE_KEY, JSON.stringify(value)); } catch { /* storage unavailable: session lasts until reload */ }
    this.scheduleRefresh();
  }

  private clear(reason: string) {
    this.endedReason.set(reason);
    this.session.set(null);
    clearTimeout(this.refreshTimer);
    try { localStorage.removeItem(STORAGE_KEY); } catch { /* storage unavailable */ }
  }

  private restore(): StoredSession | null {
    try {
      const value = JSON.parse(localStorage.getItem(STORAGE_KEY) ?? 'null');
      if (sessionValid(value)) return value;
      localStorage.removeItem(STORAGE_KEY);
    } catch { /* missing, corrupt, or from the earlier login */ }
    return null;
  }

  /** Renews the access token a minute before it expires (Keycloak access tokens last 15 minutes here). */
  private scheduleRefresh(delay?: number) {
    clearTimeout(this.refreshTimer);
    const current = this.session();
    if (!current) return;
    const wait = delay ?? Math.max(current.expiresAt - Date.now() - 60_000, 5_000);
    this.refreshTimer = setTimeout(() => void this.refresh(), Math.min(wait, 2 ** 31 - 1));
  }

  private remember(value: Record<string, string>) {
    try { sessionStorage.setItem(PENDING_KEY, JSON.stringify({ ...this.recall(), ...value })); } catch { /* storage unavailable */ }
  }
  private recall(): { verifier?: string; state?: string; redirectUri: string; returnTo?: string; base?: string } | null {
    try { return JSON.parse(sessionStorage.getItem(PENDING_KEY) ?? 'null'); } catch { return null; }
  }
}

/** Adds the access token to incident calls only, and signs out when the gateway refuses it. */
export const authInterceptor: HttpInterceptorFn = (request, next) => {
  const session = inject(AuthSession);
  let path = '';
  try { path = new URL(request.url, globalThis.location?.origin ?? 'http://localhost').pathname; } catch { /* leave as is */ }
  if (!TOKEN_PATHS.test(path)) return next(request);
  const token = session.token();
  const sent = token ? request.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : request;
  return next(sent).pipe(tap({
    error: (error: unknown) => {
      if (token && error instanceof HttpErrorResponse && error.status === 401) {
        session.logout('Your session expired. Please sign in again.');
      }
    }
  }));
};
