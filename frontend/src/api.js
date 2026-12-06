// In development the API runs on localhost:8080 (Vite runs on 5173).
// In production the same Spring Boot server serves this app, so paths are relative.
const ROOT = import.meta.env.VITE_API_URL ?? (import.meta.env.DEV ? 'http://localhost:8080' : '');
const TOKEN_KEY = 'jat.token';

function readToken() {
  try { return localStorage.getItem(TOKEN_KEY); } catch { return null; }
}

let token = readToken();
let onLoggedOut = () => {};

export const auth = {
  get token() { return token; },
  save(t) {
    token = t;
    try { localStorage.setItem(TOKEN_KEY, t); } catch { /* private mode: stays logged in until the tab closes */ }
  },
  clear() {
    token = null;
    try { localStorage.removeItem(TOKEN_KEY); } catch { /* ignore */ }
  },
  /** Called when the server says the login has expired. */
  onLoggedOut(fn) { onLoggedOut = fn; },
};

async function request(path, options = {}) {
  const headers = { 'Content-Type': 'application/json' };
  if (token) headers.Authorization = `Bearer ${token}`;
  let res;
  try {
    res = await fetch(ROOT + path, { ...options, headers });
  } catch {
    throw new Error("Can't reach the server. Check your internet connection and try again.");
  }
  if (res.status === 401 && token && !path.startsWith('/api/auth/login')) {
    auth.clear();
    onLoggedOut();
    throw new Error('Your session has expired. Please log in again.');
  }
  if (res.status === 204) return null;
  const data = await res.json().catch(() => null);
  if (!res.ok) {
    const fieldMsgs = data?.fieldErrors ? Object.values(data.fieldErrors).join(', ') : '';
    throw new Error(fieldMsgs || data?.message || `Request failed (${res.status})`);
  }
  return data;
}

const APPS = '/api/applications';

export const api = {
  register: (body) => request('/api/auth/register', { method: 'POST', body: JSON.stringify(body) }),
  login: (body) => request('/api/auth/login', { method: 'POST', body: JSON.stringify(body) }),
  me: () => request('/api/auth/me'),
  deleteAccount: () => request('/api/auth/me', { method: 'DELETE' }),

  list: () => request(APPS),
  create: (body) => request(APPS, { method: 'POST', body: JSON.stringify(body) }),
  importAll: (rows) => request(`${APPS}/import`, { method: 'POST', body: JSON.stringify(rows) }),
  update: (id, body) => request(`${APPS}/${id}`, { method: 'PUT', body: JSON.stringify(body) }),
  updateStatus: (id, status) => request(`${APPS}/${id}/status`, { method: 'PATCH', body: JSON.stringify({ status }) }),
  remove: (id) => request(`${APPS}/${id}`, { method: 'DELETE' }),
};

// [API value, label, css class]
export const STATUSES = [
  ['TODO', 'To apply', 'todo'],
  ['APPLIED', 'Applied', 'applied'],
  ['TEST', 'Test / assessment', 'test'],
  ['INTERVIEW', 'Interview', 'interview'],
  ['OFFER', 'Offer', 'offer'],
  ['REJECTED', 'Rejected', 'rejected'],
  ['NO_REPLY', 'No reply', 'noreply'],
];
export const LABEL = Object.fromEntries(STATUSES.map(([k, l]) => [k, l]));
export const CSS = Object.fromEntries(STATUSES.map(([k, , c]) => [k, c]));
