import { createContext, useContext, useEffect, useState, useCallback } from 'react';
import { authApi, setSession, clearSession, getStoredUser, getToken } from '../services/api';

const AuthContext = createContext(null);

export const LAYERS = ['Embankment', 'Subgrade', 'GSB', 'WMM', 'DBM', 'BC'];

export const ROLES = {
  ADMIN: 'ADMIN',
  PM: 'PROJECT_MANAGER',
  ENGINEER: 'ENGINEER',
  CONTRACTOR: 'CONTRACTOR',
};

export const ROLE_LABELS = {
  ADMIN: 'Admin',
  PROJECT_MANAGER: 'Project Manager',
  ENGINEER: 'Engineer',
  CONTRACTOR: 'Contractor',
};

export function normalizeRole(role) {
  if (!role) return null;
  const r = String(role).toUpperCase();
  if (r.includes('ADMIN')) return 'ADMIN';
  if (r.includes('MANAGER') || r === 'PM') return 'PROJECT_MANAGER';
  if (r.includes('ENGINEER')) return 'ENGINEER';
  if (r.includes('CONTRACTOR')) return 'CONTRACTOR';
  return r;
}

export function AuthProvider({ children }) {
  const [user, setUser] = useState(() => getStoredUser());
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    const token = getToken();
    if (!token) {
      setLoading(false);
      return;
    }
    authApi
      .me()
      .then((me) => {
        const u = me?.user || me;
        if (u) {
          setUser(u);
          setSession(token, u);
        }
      })
      .catch(() => {
        // Token invalid — interceptor already cleared it on 401.
        setUser(null);
      })
      .finally(() => setLoading(false));
  }, []);

  // Role-aware login: the selected role is sent to the backend, which
  // rejects a mismatch (403/409) or a pending/unverified account with a
  // clear message. Errors are re-thrown verbatim for the caller to show.
  const login = useCallback(async (email, password, role) => {
    const data = await authApi.login(email, password, role);
    const token = data?.token;
    const u = data?.user || data;
    if (!token) throw new Error('Login did not return a token');
    setSession(token, u);
    setUser(u);
    return u;
  }, []);

  // Sync the context after a profile edit (name/company) without re-login.
  const refreshUser = useCallback((updated) => {
    const u = updated?.user || updated;
    if (!u) return;
    const token = getToken();
    if (token) setSession(token, u);
    setUser(u);
  }, []);

  const logout = useCallback(async () => {
    try {
      await authApi.logout();
    } catch {
      /* logout is best-effort */
    }
    clearSession();
    setUser(null);
  }, []);

  const role = normalizeRole(user?.role);

  return (
    <AuthContext.Provider value={{ user, role, loading, login, logout, refreshUser, isAuthenticated: !!user }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used inside AuthProvider');
  return ctx;
}
