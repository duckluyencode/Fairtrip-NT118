import type { AuthProvider } from 'react-admin';
import { API_URL, clearTokens, hasSession, httpClient, refreshToken, saveTokens } from './api';

interface Session {
  accessToken: string;
  refreshToken: string;
  user: { id: number; fullName: string; role: 'USER' | 'ADMIN' };
}

/** Admins sign in with their TripFair account (POST /auth/login). */
export const authProvider: AuthProvider = {
  async login({ username, password }: { username: string; password: string }) {
    const res = await fetch(`${API_URL}/auth/login`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ contact: username, password }),
    });
    if (!res.ok) {
      throw new Error('Sai email/số điện thoại hoặc mật khẩu');
    }
    const session = (await res.json()) as Session;
    if (session.user.role !== 'ADMIN') {
      throw new Error('Tài khoản này không có quyền admin');
    }
    saveTokens(session);
  },

  async logout() {
    const token = refreshToken();
    clearTokens();
    if (token) {
      // Best effort: the session ends locally even if the server cannot be reached.
      await fetch(`${API_URL}/auth/logout`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ refreshToken: token }),
      }).catch(() => undefined);
    }
  },

  checkAuth() {
    return hasSession() ? Promise.resolve() : Promise.reject();
  },

  // httpClient already tried a refresh; a 401 here means the session is over.
  checkError(error: { status?: number }) {
    if (error.status === 401) {
      clearTokens();
      return Promise.reject();
    }
    return Promise.resolve();
  },

  async getIdentity() {
    const { json } = await httpClient(`${API_URL}/me`);
    return { id: json.id, fullName: json.fullName };
  },
};
