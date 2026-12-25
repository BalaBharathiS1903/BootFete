import axios from 'axios';

const configuredBase = (import.meta.env?.VITE_API_BASE_URL || '').trim();
export const BACKEND_ORIGIN = configuredBase ? configuredBase.replace(/\/api\/?$/, '') : '';

export const TOKEN_KEY = 'bootfete_token';
export const USER_KEY = 'bootfete_user';

export function getStoredToken() {
  return localStorage.getItem(TOKEN_KEY) || localStorage.getItem('bootfeet_token') || '';
}

export function getStoredUser() {
  try {
    const raw = localStorage.getItem(USER_KEY);
    if (raw) return JSON.parse(raw);
    const role = localStorage.getItem('bootfeet_role');
    const username = localStorage.getItem('bootfeet_username');
    if (role || username) {
      return {
        userId: localStorage.getItem('bootfeet_user_id'),
        username,
        role,
      };
    }
    return null;
  } catch {
    return null;
  }
}

export function saveAuthSession(data) {
  if (!data?.token) return;
  localStorage.setItem(TOKEN_KEY, data.token);
  localStorage.setItem(
    USER_KEY,
    JSON.stringify({
      userId: data.userId,
      username: data.username?.startsWith('pending-') ? 'Participant' : data.username,
      role: data.role,
    })
  );
  // Keep legacy keys synchronized cleanly
  localStorage.setItem('bootfeet_token', data.token);
  localStorage.setItem('bootfeet_role', data.role || '');
  localStorage.setItem('bootfeet_username', data.username || '');
  if (data.userId != null) localStorage.setItem('bootfeet_user_id', String(data.userId));
}

export function clearAuthSession() {
  localStorage.removeItem(TOKEN_KEY);
  localStorage.removeItem(USER_KEY);
  localStorage.removeItem('bootfeet_token');
  localStorage.removeItem('bootfeet_role');
  localStorage.removeItem('bootfeet_username');
  localStorage.removeItem('bootfeet_user_id');
}

export function getRoleHomePath(role) {
  if (role === 'ADMIN') return '/admin';
  if (role === 'EVENT_HEAD') return '/event-lead';
  if (role === 'STUDENT') return '/student/dashboard';
  return '/';
}

export function formatApiError(err, fallback = 'Something went wrong. Please try again.') {
  const data = err?.response?.data;
  if (err?.response?.status >= 500) {
    if (err.config?.url?.startsWith('/api/public/') && typeof data?.error === 'string' &&
        data.error.length <= 160 && !/[\r\n]/.test(data.error)) return data.error;
    return 'The server could not complete this request. Please try again.';
  }
  if (err?.response?.status === 403) return 'You do not have permission to perform this action.';
  if (!data) return err?.request ? 'Unable to reach the server. Check your connection and retry.' : fallback;
  if (data.fields && typeof data.fields === 'object') {
    const details = Object.entries(data.fields)
      .map(([k, v]) => `${k}: ${v}`)
      .join(' | ');
    if (details) return `${data.error || 'Validation failed'} — ${details}`;
  }
  return data.error || data.message || fallback;
}

export const api = axios.create({
  timeout: 30000,
  baseURL: BACKEND_ORIGIN,
});

api.interceptors.request.use((config) => {
  if (!(config.data instanceof FormData) && !config.headers['Content-Type']) {
    config.headers['Content-Type'] = 'application/json';
  }
  const token = getStoredToken();
  const url = config.url || '';
  const normalized = url.startsWith('/api') ? url : `/api${url}`;
  const isLoginEndpoint =
    normalized === '/api/auth/send-otp' || normalized === '/api/auth/verify-otp' ||
    normalized === '/api/auth/otp' || normalized === '/api/auth/login' || normalized === '/api/admin/auth/login';
  const needsAuth =
    !isLoginEndpoint &&
    (normalized.startsWith('/api/admin') ||
      normalized.startsWith('/api/event-lead') ||
      normalized.startsWith('/api/student') ||
      normalized.startsWith('/api/messages') ||
      normalized.startsWith('/api/auth'));

  if (token && needsAuth) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

api.interceptors.response.use(
  (res) => res,
  (err) => {
    const path = window.location.pathname;
    const isProtectedPath =
      path.startsWith('/admin') ||
      path.startsWith('/event-lead') ||
      path.startsWith('/student');

    if (
      (err.response?.status === 401 || (err.response?.status === 403 && !getStoredUser()?.userId)) &&
      isProtectedPath &&
      !path.includes('/login')
    ) {
      clearAuthSession();
      window.location.href = path.startsWith('/admin') ? '/admin/login' : '/login';
    }
    return Promise.reject(err);
  }
);

export default api;
