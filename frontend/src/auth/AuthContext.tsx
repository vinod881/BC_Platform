import { createContext, ReactNode, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { useQueryClient } from '@tanstack/react-query';
import { api, refreshSession, setAccessToken, setSessionEndedHandler } from '../api/client';
import type { Me, TokenResponse } from '../api/types';

interface AuthState {
  me: Me | null;
  loading: boolean;
  login: (username: string, password: string) => Promise<Me>;
  logout: () => Promise<void>;
  reload: () => Promise<void>;
  isSuper: boolean;
}

const Ctx = createContext<AuthState | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [me, setMe] = useState<Me | null>(null);
  const [loading, setLoading] = useState(true);
  const queryClient = useQueryClient();

  const clear = useCallback(() => {
    setAccessToken(null);
    setMe(null);
    queryClient.clear();
  }, [queryClient]);

  useEffect(() => {
    setSessionEndedHandler(clear);
    refreshSession()
      .then((t) => setMe(t.admin))
      .catch(() => setMe(null))
      .finally(() => setLoading(false));
  }, [clear]);

  const login = useCallback(async (username: string, password: string) => {
    const r = await api.post<TokenResponse>('/auth/login', { username, password });
    setAccessToken(r.data.accessToken);
    setMe(r.data.admin);
    return r.data.admin;
  }, []);

  const logout = useCallback(async () => {
    try {
      await api.post('/auth/logout');
    } catch {
      // the session may already be gone; signing out locally is enough
    } finally {
      clear();
    }
  }, [clear]);

  const reload = useCallback(async () => {
    const t = await refreshSession();
    setMe(t.admin);
  }, []);

  const value = useMemo(
    () => ({ me, loading, login, logout, reload, isSuper: me?.role === 'SUPER_ADMIN' }),
    [me, loading, login, logout, reload],
  );
  return <Ctx.Provider value={value}>{children}</Ctx.Provider>;
}

export function useAuth(): AuthState {
  const v = useContext(Ctx);
  if (!v) {
    throw new Error('useAuth must be used inside AuthProvider');
  }
  return v;
}
