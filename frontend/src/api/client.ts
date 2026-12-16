import axios, { AxiosError, InternalAxiosRequestConfig } from 'axios';
import type { TokenResponse } from './types';

export const api = axios.create({ baseURL: '/api', withCredentials: true });

let accessToken: string | null = null;
let onSessionEnded: () => void = () => undefined;
let refreshing: Promise<TokenResponse> | null = null;

export function setAccessToken(token: string | null) {
  accessToken = token;
}

export function setSessionEndedHandler(handler: () => void) {
  onSessionEnded = handler;
}

api.interceptors.request.use((config) => {
  if (accessToken) {
    config.headers.set('Authorization', `Bearer ${accessToken}`);
  }
  return config;
});

export async function refreshSession(): Promise<TokenResponse> {
  if (!refreshing) {
    refreshing = axios
      .post<TokenResponse>('/api/auth/refresh', null, { withCredentials: true })
      .then((r) => {
        accessToken = r.data.accessToken;
        return r.data;
      })
      .finally(() => {
        refreshing = null;
      });
  }
  return refreshing;
}

api.interceptors.response.use(
  (r) => r,
  async (error: AxiosError) => {
    const original = error.config as (InternalAxiosRequestConfig & { _retried?: boolean }) | undefined;
    const url = original?.url ?? '';
    if (error.response?.status === 401 && original && !original._retried && !url.startsWith('/auth/')) {
      original._retried = true;
      try {
        await refreshSession();
        return api(original);
      } catch {
        accessToken = null;
        onSessionEnded();
      }
    }
    return Promise.reject(error);
  },
);

/** Turns any failure into a message that is safe and useful to show to the person. */
export function errorMessage(error: unknown): string {
  if (axios.isAxiosError(error)) {
    const data = error.response?.data as { message?: string; errors?: { message?: string }[] } | undefined;
    if (data?.message) {
      return data.message;
    }
    if (!error.response) {
      return 'Cannot reach the server. Check that the application is running.';
    }
    return `Something went wrong (${error.response.status}).`;
  }
  return error instanceof Error ? error.message : 'Something went wrong.';
}

export function errorCode(error: unknown): string | undefined {
  if (axios.isAxiosError(error)) {
    return (error.response?.data as { code?: string } | undefined)?.code;
  }
  return undefined;
}

/** Downloads a file from an authenticated endpoint. */
export async function download(url: string, params?: Record<string, unknown>) {
  const r = await api.get<Blob>(url, { params, responseType: 'blob' });
  const disposition = String(r.headers['content-disposition'] ?? '');
  const match = /filename\*?=(?:UTF-8'')?"?([^";]+)"?/i.exec(disposition);
  const name = match ? decodeURIComponent(match[1]) : 'download';
  const href = URL.createObjectURL(r.data);
  const a = document.createElement('a');
  a.href = href;
  a.download = name;
  document.body.appendChild(a);
  a.click();
  a.remove();
  URL.revokeObjectURL(href);
}
