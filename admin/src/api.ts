import { HttpError, fetchUtils } from 'react-admin';

/** The backend API; /api is forwarded to the server by the Vite dev server. */
export const API_URL = '/api/v1';

const ACCESS = 'tripfair.accessToken';
const REFRESH = 'tripfair.refreshToken';

interface Tokens {
  accessToken: string;
  refreshToken: string;
}

export function saveTokens(tokens: Tokens): void {
  localStorage.setItem(ACCESS, tokens.accessToken);
  localStorage.setItem(REFRESH, tokens.refreshToken);
}

export function clearTokens(): void {
  localStorage.removeItem(ACCESS);
  localStorage.removeItem(REFRESH);
}

export function hasSession(): boolean {
  return localStorage.getItem(REFRESH) !== null;
}

export function refreshToken(): string | null {
  return localStorage.getItem(REFRESH);
}

// One refresh at a time: refresh tokens are single use, so parallel refreshes would fail.
let refreshing: Promise<boolean> | null = null;

/** Swaps the refresh token for new tokens; false when the session is over. */
function refresh(): Promise<boolean> {
  refreshing ??= (async () => {
    const token = localStorage.getItem(REFRESH);
    if (!token) return false;
    const res = await fetch(`${API_URL}/auth/refresh`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ refreshToken: token }),
    });
    if (!res.ok) {
      clearTokens();
      return false;
    }
    saveTokens((await res.json()) as Tokens);
    return true;
  })().finally(() => {
    refreshing = null;
  });
  return refreshing;
}

function withToken(options: fetchUtils.Options = {}): fetchUtils.Options {
  const headers = new Headers(options.headers ?? { Accept: 'application/json' });
  headers.set('Authorization', `Bearer ${localStorage.getItem(ACCESS) ?? ''}`);
  return { ...options, headers };
}

/** fetchJson with the access token; on 401 it refreshes once and retries. */
export async function httpClient(url: string, options: fetchUtils.Options = {}) {
  try {
    return await fetchUtils.fetchJson(url, withToken(options));
  } catch (error) {
    if (error instanceof HttpError && error.status === 401 && (await refresh())) {
      return fetchUtils.fetchJson(url, withToken(options));
    }
    throw error;
  }
}
