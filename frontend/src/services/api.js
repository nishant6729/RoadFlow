import axios from 'axios';
import toast from 'react-hot-toast';

const TOKEN_KEY = 'roadflow_token';
const USER_KEY = 'roadflow_user';

const api = axios.create({
  baseURL: import.meta.env.VITE_API_URL || '/api',
  headers: { 'Content-Type': 'application/json' },
});

// Attach JWT
api.interceptors.request.use((config) => {
  const token = localStorage.getItem(TOKEN_KEY);
  if (token) config.headers.Authorization = `Bearer ${token}`;
  return config;
});

// Unwrap the {success, data, message} envelope defensively, and handle 401.
api.interceptors.response.use(
  (response) => {
    const body = response.data;
    if (body && typeof body === 'object' && 'success' in body) {
      if (body.success === false) {
        const err = new Error(body.message || 'Request failed');
        err.backendMessage = body.message;
        throw err;
      }
      response.data = body.data !== undefined ? body.data : body;
    }
    return response;
  },
  (error) => {
    const status = error.response?.status;
    const backendMessage =
      error.response?.data?.message ||
      error.response?.data?.error ||
      error.backendMessage ||
      error.message;
    if (status === 401) {
      localStorage.removeItem(TOKEN_KEY);
      localStorage.removeItem(USER_KEY);
      if (!window.location.pathname.startsWith('/login')) {
        window.location.href = '/login';
      }
    }
    const err = new Error(backendMessage || 'Request failed');
    err.status = status;
    err.backendMessage = backendMessage;
    return Promise.reject(err);
  },
);

/** Normalise list responses: array, Spring Page {content}, or {items}. */
export function toArray(payload) {
  if (Array.isArray(payload)) return payload;
  if (payload && Array.isArray(payload.content)) return payload.content;
  if (payload && Array.isArray(payload.items)) return payload.items;
  if (payload && Array.isArray(payload.data)) return payload.data;
  return [];
}

/** Show a backend error verbatim (chainage errors carry the stretch). */
export function showError(err, fallback = 'Something went wrong') {
  toast.error(err?.backendMessage || err?.message || fallback);
}

export function getToken() {
  return localStorage.getItem(TOKEN_KEY);
}
export function setSession(token, user) {
  localStorage.setItem(TOKEN_KEY, token);
  if (user) localStorage.setItem(USER_KEY, JSON.stringify(user));
}
export function clearSession() {
  localStorage.removeItem(TOKEN_KEY);
  localStorage.removeItem(USER_KEY);
}
export function getStoredUser() {
  try {
    const raw = localStorage.getItem(USER_KEY);
    return raw ? JSON.parse(raw) : null;
  } catch {
    return null;
  }
}

// ---------------------------------------------------------------- auth
export const authApi = {
  login: (email, password, role) =>
    api
      .post('/auth/login', role ? { email, password, role } : { email, password })
      .then((r) => r.data),
  register: (payload) => api.post('/auth/register', payload).then((r) => r.data),
  verify: (token) => api.get('/auth/verify', { params: { token } }).then((r) => r.data),
  resendVerification: (email) => api.post('/auth/resend-verification', { email }).then((r) => r.data),
  forgotPassword: (email) => api.post('/auth/forgot-password', { email }).then((r) => r.data),
  resetPassword: (payload) => api.post('/auth/reset-password', payload).then((r) => r.data),
  changePassword: (payload) => api.post('/auth/change-password', payload).then((r) => r.data),
  me: () => api.get('/auth/me').then((r) => r.data),
  logout: () => api.post('/auth/logout').then((r) => r.data).catch(() => ({})),
};

// ---------------------------------------------------------------- profile (own record only)
export const profileApi = {
  me: () => api.get('/profile/me').then((r) => r.data),
  update: (payload) => api.put('/profile/me', payload).then((r) => r.data),
};

// ---------------------------------------------------------------- packages
export const packageApi = {
  list: () => api.get('/packages').then((r) => toArray(r.data)),
  get: (id) => api.get(`/packages/${id}`).then((r) => r.data),
  create: (payload) => api.post('/packages', payload).then((r) => r.data),
  update: (id, payload) => api.put(`/packages/${id}`, payload).then((r) => r.data),
  progress: (id) => api.get(`/packages/${id}/progress`).then((r) => r.data),
  activate: (id) => api.post(`/packages/${id}/activate`).then((r) => r.data),
  deactivate: (id) => api.post(`/packages/${id}/deactivate`).then((r) => r.data),
};

// ---------------------------------------------------------------- RFIs
export const rfiApi = {
  list: (params = {}) => api.get('/rfis', { params }).then((r) => toArray(r.data)),
  get: (id) => api.get(`/rfis/${id}`).then((r) => r.data),
  create: (payload) => api.post('/rfis', payload).then((r) => r.data),
  update: (id, payload) => api.put(`/rfis/${id}`, payload).then((r) => r.data),
  submit: (id) => api.post(`/rfis/${id}/submit`).then((r) => r.data),
  schedule: (id, payload = {}) => api.post(`/rfis/${id}/schedule`, payload).then((r) => r.data),
  inspect: (id, payload = {}) => api.post(`/rfis/${id}/inspect`, payload).then((r) => r.data),
  approve: (id, payload = {}) => api.post(`/rfis/${id}/approve`, payload).then((r) => r.data),
  reject: (id, payload = {}) => api.post(`/rfis/${id}/reject`, payload).then((r) => r.data),
  partialApprove: (id, payload) => api.post(`/rfis/${id}/partial-approve`, payload).then((r) => r.data),
  resubmit: (id, payload = {}) => api.post(`/rfis/${id}/resubmit`, payload).then((r) => r.data),
  audit: (id) => api.get(`/rfis/${id}/audit`).then((r) => toArray(r.data)),
};

// ---------------------------------------------------------------- progress
export const progressApi = {
  // GET /progress/overview returns a LIST of PackageProgressDto
  overview: () => api.get('/progress/overview').then((r) => toArray(r.data)),
  package: (id) => api.get(`/progress/packages/${id}`).then((r) => r.data),
  stripView: (packageId) =>
    api.get('/progress/strip-view', { params: { packageId } }).then((r) => r.data),
  // packageId is REQUIRED by the backend
  plannedVsActual: (packageId) =>
    api.get('/progress/planned-vs-actual', { params: { packageId } }).then((r) => toArray(r.data)),
};

// ---------------------------------------------------------------- reports
// Both report endpoints take NO query params; filter client-side.
export const reportApi = {
  stuckStretches: () => api.get('/reports/stuck-stretches').then((r) => toArray(r.data)),
  overdueRfis: () => api.get('/reports/overdue-rfis').then((r) => toArray(r.data)),
};

// ---------------------------------------------------------------- audit
export const auditApi = {
  get: (entityType, entityId) => api.get(`/audit/${entityType}/${entityId}`).then((r) => toArray(r.data)),
};

// ---------------------------------------------------------------- admin / plans / layers
export const adminApi = {
  users: () => api.get('/admin/users').then((r) => toArray(r.data)),
  createUser: (payload) => api.post('/admin/users', payload).then((r) => r.data),
  updateUser: (id, payload) => api.put(`/admin/users/${id}`, payload).then((r) => r.data),
  dashboard: () => api.get('/admin/dashboard').then((r) => r.data),
  pendingUsers: () => api.get('/admin/pending-users').then((r) => toArray(r.data)),
  approveUser: (id) => api.post(`/admin/users/${id}/approve`).then((r) => r.data),
  rejectUser: (id) => api.post(`/admin/users/${id}/reject`).then((r) => r.data),
  verifyUser: (id) => api.post(`/admin/users/${id}/verify`).then((r) => r.data),
};

export const planApi = {
  list: (params = {}) => api.get('/plans', { params }).then((r) => toArray(r.data)),
  create: (payload) => api.post('/plans', payload).then((r) => r.data),
};

export const layerApi = {
  list: () => api.get('/layers').then((r) => toArray(r.data)),
};

// Cached layer list (layers rarely change; avoids refetching on every page).
let layersCache = null;
let layersPromise = null;
export function getLayersCached() {
  if (layersCache) return Promise.resolve(layersCache);
  if (!layersPromise) {
    layersPromise = layerApi
      .list()
      .then((list) => {
        layersCache = [...list].sort((a, b) => (a.orderIndex ?? 0) - (b.orderIndex ?? 0));
        return layersCache;
      })
      .catch((err) => {
        layersPromise = null;
        throw err;
      });
  }
  return layersPromise;
}

export default api;
