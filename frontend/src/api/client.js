import axios from 'axios';

const baseURL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api';
export const BACKEND_ORIGIN = baseURL.replace(/\/api\/?$/, '');

export const TOKEN_KEY = 'bootfeet_token';
export const LEGACY_ADMIN_TOKEN_KEY = 'bootfeet_admin_token';
export const USER_KEY = 'bootfeet_user';

export function getStoredToken() {
  return localStorage.getItem(TOKEN_KEY) || localStorage.getItem(LEGACY_ADMIN_TOKEN_KEY) || '';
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
  headers: { 'Content-Type': 'application/json' }
});

api.interceptors.request.use((config) => {
  const token = getStoredToken();
  const url = config.url || '';
  const needsAuth =
    url.startsWith('/admin') ||
    url.startsWith('/team-lead') ||
    url.startsWith('/student') ||
    (url.startsWith('/auth') && !url.startsWith('/auth/login'));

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
      path.startsWith('/team-lead') ||
      path.startsWith('/student') ||
      path === '/change-password';

    if ((err.response?.status === 401 || (err.response?.status === 403 && !getStoredUser()?.userId)) && isProtectedPath && !path.includes('/login')) {
      clearAuthSession();
      window.location.href = path.startsWith('/admin') ? '/admin/login' : '/login';
    }
    return Promise.reject(err);
  }
);
