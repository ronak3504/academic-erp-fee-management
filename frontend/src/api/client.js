// Thin fetch wrapper: attaches the JWT, parses JSON and turns API errors into exceptions.
const TOKEN_KEY = 'erp_fee_token';

export const tokenStore = {
  get: () => sessionStorage.getItem(TOKEN_KEY),
  set: (t) => sessionStorage.setItem(TOKEN_KEY, t),
  clear: () => sessionStorage.removeItem(TOKEN_KEY),
};

export class ApiError extends Error {
  constructor(status, message, details = []) {
    super(message);
    this.status = status;
    this.details = details;
  }
}

let onUnauthorized = () => {};
export const setUnauthorizedHandler = (fn) => { onUnauthorized = fn; };

async function request(method, url, body, signal) {
  const headers = { Accept: 'application/json' };
  const token = tokenStore.get();
  if (token) headers.Authorization = `Bearer ${token}`;
  if (body !== undefined) headers['Content-Type'] = 'application/json';

  let res;
  try {
    res = await fetch(url, { method, headers, body: body !== undefined ? JSON.stringify(body) : undefined, signal });
  } catch (e) {
    if (e.name === 'AbortError') throw e;   // cancelled by the caller, not a failure
    throw new ApiError(0, 'Cannot reach the server. Is the backend running on port 8080?');
  }

  if (res.status === 204) return null;
  const data = await res.json().catch(() => null);
  signal?.throwIfAborted();
  if (!res.ok) {
    if (res.status === 401 && !url.endsWith('/auth/login')) onUnauthorized();
    throw new ApiError(res.status, data?.message || `Request failed (${res.status})`, data?.details || []);
  }
  return data;
}

const qs = (params) => {
  const p = new URLSearchParams();
  Object.entries(params || {}).forEach(([k, v]) => { if (v !== '' && v != null) p.append(k, v); });
  const s = p.toString();
  return s ? `?${s}` : '';
};

export const api = {
  login: (email, password) => request('POST', '/api/auth/login', { email, password }),
  me: () => request('GET', '/api/auth/me'),

  domains: () => request('GET', '/api/domains'),
  students: (params) => request('GET', `/api/students${qs(params)}`),
  student: (id) => request('GET', `/api/students/${id}`),
  categories: () => request('GET', '/api/fee-categories'),

  /** One page of records: { content, page (zero-based), size, totalElements, totalPages, totalAmount } */
  fees: (params, signal) => request('GET', `/api/fees${qs(params)}`, undefined, signal),
  fee: (id) => request('GET', `/api/fees/${id}`),
  summary: () => request('GET', '/api/fees/summary'),
  createStudentFee: (payload) => request('POST', '/api/fees/student', payload),
  createDomainFee: (payload) => request('POST', '/api/fees/domain', payload),
  updateFee: (id, payload) => request('PUT', `/api/fees/${id}`, payload),
  deleteFee: (id) => request('DELETE', `/api/fees/${id}`),
};
