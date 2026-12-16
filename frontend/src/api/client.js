import axios from 'axios';

const baseURL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api';
export const BACKEND_ORIGIN = baseURL.replace(/\/api\/?$/, '');

export const TOKEN_KEY = 'bootfeet_token';
export const LEGACY_ADMIN_TOKEN_KEY = 'bootfeet_admin_token';
export const USER_KEY = 'bootfeet_user';

export function isTokenExpired(token) {
  if (!token || typeof token !== 'string') return true;
  const parts = token.split('.');
  if (parts.length !== 3) return true;
  try {
    const base64 = parts[1].replace(/-/g, '+').replace(/_/g, '/');
    const padded = base64 + '='.repeat((4 - (base64.length % 4)) % 4);
    const payload = JSON.parse(atob(padded));
    if (typeof payload.exp !== 'number') return true;
    return payload.exp * 1000 <= Date.now();
  } catch {
    return true;
  }
}

export function getStoredToken() {
  const token = localStorage.getItem(TOKEN_KEY) || localStorage.getItem(LEGACY_ADMIN_TOKEN_KEY) || '';
  if (!token) return '';
  if (isTokenExpired(token)) {
    clearAuthSession();
    return '';
  }
  return token;
}

export function getStoredUser() {
  try {
    const raw = localStorage.getItem(USER_KEY);
    return raw ? JSON.parse(raw) : null;
  } catch {
    return null;
  }
}

export function saveAuthSession(data) {
  if (!data?.token) return;
  localStorage.setItem(TOKEN_KEY, data.token);
  if (data.role === 'ADMIN') {
    localStorage.setItem(LEGACY_ADMIN_TOKEN_KEY, data.token);
  } else {
    localStorage.removeItem(LEGACY_ADMIN_TOKEN_KEY);
  }
  localStorage.setItem(
    USER_KEY,
    JSON.stringify({
      userId: data.userId,
      username: data.username,
      role: data.role,
      mustChangePassword: Boolean(data.mustChangePassword)
    })
  );
}

export function clearAuthSession() {
  localStorage.removeItem(TOKEN_KEY);
  localStorage.removeItem(LEGACY_ADMIN_TOKEN_KEY);
  localStorage.removeItem(USER_KEY);
}

export function getRoleHomePath(role) {
  if (role === 'ADMIN') return '/admin/dashboard';
  if (role === 'TEAM_LEAD') return '/team-lead/dashboard';
  if (role === 'STUDENT') return '/student/dashboard';
  return '/';
}

export const api = axios.create({
  baseURL,
  timeout: 30000,
  headers: { 'Content-Type': 'application/json' }
});

function isPublicAuthOrOpenUrl(url) {
  if (!url) return false;
  return (
    url.startsWith('/public/') ||
    url.startsWith('/payments/') ||
    url === '/auth/login' ||
    url === '/auth/request-otp' ||
    url === '/admin/auth/login'
  );
}

api.interceptors.request.use((config) => {
  const url = config.url || '';
  if (isPublicAuthOrOpenUrl(url)) {
    if (config.headers?.Authorization) {
      delete config.headers.Authorization;
    }
    return config;
  }

  const token = getStoredToken();
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

let redirectingOnUnauthorized = false;

api.interceptors.response.use(
  (res) => res,
  (err) => {
    const path = window.location.pathname;
    const isProtectedPath =
      path.startsWith('/admin') ||
      path.startsWith('/team-lead') ||
      path.startsWith('/student') ||
      path === '/change-password';

    const status = err.response?.status;
    if (status === 403 && err.response?.data?.mustChangePassword && path !== '/change-password') {
      const user = getStoredUser();
      if (user) {
        localStorage.setItem(USER_KEY, JSON.stringify({ ...user, mustChangePassword: true }));
      }
      window.location.href = '/change-password';
      return Promise.reject(err);
    }

    if (status === 401 && isProtectedPath && !path.includes('/login') && !redirectingOnUnauthorized) {
      redirectingOnUnauthorized = true;
      clearAuthSession();
      window.location.href = path.startsWith('/admin') ? '/admin/login' : '/login';
    }
    return Promise.reject(err);
  }
);

export async function fetchProtectedImageObjectUrl(endpointPath) {
  const relative = endpointPath.startsWith('/api/') ? endpointPath.slice(4) : endpointPath;
  const res = await api.get(relative, { responseType: 'blob' });
  return URL.createObjectURL(res.data);
}
