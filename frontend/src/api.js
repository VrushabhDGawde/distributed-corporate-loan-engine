export const SERVICE_URLS = {
  onboarding: 'http://localhost:8081',
  limit: 'http://localhost:8082',
  disbursement: 'http://localhost:8083',
  payment: 'http://localhost:8084'
};

export function getStoredAuth() {
  try {
    const raw = localStorage.getItem('corploan_auth');
    return raw ? JSON.parse(raw) : null;
  } catch {
    return null;
  }
}

export function saveAuth(auth) {
  localStorage.setItem('corploan_auth', JSON.stringify(auth));
}

export function clearAuth() {
  localStorage.removeItem('corploan_auth');
}

export async function apiRequest(url, options = {}) {
  const auth = getStoredAuth();
  const headers = {
    'Content-Type': 'application/json',
    ...(auth?.token ? { Authorization: `Bearer ${auth.token}` } : {}),
    ...(options.headers || {})
  };

  const response = await fetch(url, { ...options, headers });
  const text = await response.text();
  let data = null;
  try {
    data = text ? JSON.parse(text) : null;
  } catch {
    data = null;
  }

  if (!response.ok) {
    const msg = data?.message || data?.error || `HTTP ${response.status}`;
    throw new Error(msg);
  }
  return data;
}
