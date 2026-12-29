const API_BASE = import.meta.env.VITE_API_BASE_URL || '/api';

let authToken = sessionStorage.getItem('et_token') || null;

export function setAuthToken(token) {
  authToken = token;
  if (token) {
    sessionStorage.setItem('et_token', token);
  } else {
    sessionStorage.removeItem('et_token');
  }
}

export function getAuthToken() {
  return authToken;
}

async function request(path, options = {}) {
  const headers = {
    ...(options.body ? { 'Content-Type': 'application/json' } : {}),
    ...(authToken ? { Authorization: `Bearer ${authToken}` } : {}),
    ...options.headers,
  };

  const response = await fetch(`${API_BASE}${path}`, {
    ...options,
    headers,
  });

  if (!response.ok) {
    let errorMessage = `Request failed (${response.status})`;
    try {
      const data = await response.json();
      errorMessage = data.message || errorMessage;
    } catch {
      // ignore non-JSON error bodies
    }
    const error = new Error(errorMessage);
    error.status = response.status;
    throw error;
  }

  if (response.status === 204) return null;
  const contentType = response.headers.get('content-type') || '';
  if (contentType.includes('application/json')) {
    return response.json();
  }
  return response;
}

export const apiClient = {
  login: (email, password) =>
    request('/auth/login', {
      method: 'POST',
      body: JSON.stringify({ email, password }),
    }),

  register: (name, email, password) =>
    request('/auth/register', {
      method: 'POST',
      body: JSON.stringify({ name, email, password }),
    }),

  getDashboard: (fromDate, toDate) => {
    const params = new URLSearchParams();
    if (fromDate) params.set('fromDate', fromDate);
    if (toDate) params.set('toDate', toDate);
    const qs = params.toString();
    return request(`/dashboard${qs ? `?${qs}` : ''}`);
  },

  listExpenses: ({ fromDate, toDate, categoryId, userName, approved, minAmount, maxAmount, search, cursor, size = 20 } = {}) => {
    const params = new URLSearchParams();
    if (fromDate) params.set('fromDate', fromDate);
    if (toDate) params.set('toDate', toDate);
    if (categoryId) params.set('categoryId', categoryId);
    if (userName) params.set('userName', userName);
    if (approved !== '' && approved !== undefined && approved !== null) params.set('approved', String(approved));
    if (minAmount !== '' && minAmount !== undefined && minAmount !== null) params.set('minAmount', String(minAmount));
    if (maxAmount !== '' && maxAmount !== undefined && maxAmount !== null) params.set('maxAmount', String(maxAmount));
    if (search) params.set('search', search);
    if (cursor) params.set('cursor', cursor);
    if (size) params.set('size', String(size));
    return request(`/expenses?${params.toString()}`);
  },
  getExpense: (id) => request(`/expenses/${id}`),
  createExpense: (payload) =>
    request('/expenses', { method: 'POST', body: JSON.stringify(payload) }),
  updateExpense: (id, payload) =>
    request(`/expenses/${id}`, { method: 'PUT', body: JSON.stringify(payload) }),
  deleteExpense: (id) => request(`/expenses/${id}`, { method: 'DELETE' }),
  toggleExpenseApproval: (id, approved) =>
    request(`/expenses/${id}/approve?approved=${approved}`, { method: 'PUT' }),

  listCategories: () => request('/categories'),
  createCategory: (payload) =>
    request('/categories', { method: 'POST', body: JSON.stringify(payload) }),
  updateCategory: (id, payload) =>
    request(`/categories/${id}`, { method: 'PUT', body: JSON.stringify(payload) }),
  toggleCategoryActive: (id, active) =>
    request(`/categories/${id}/active?active=${active}`, { method: 'PUT' }),
  deleteCategory: (id) => request(`/categories/${id}`, { method: 'DELETE' }),

  listRules: () => request('/rules'),
  createRule: (payload) =>
    request('/rules', { method: 'POST', body: JSON.stringify(payload) }),
  updateRule: (id, payload) =>
    request(`/rules/${id}`, { method: 'PUT', body: JSON.stringify(payload) }),
  deleteRule: (id) => request(`/rules/${id}`, { method: 'DELETE' }),
  testRule: (payload) =>
    request('/rules/test', { method: 'POST', body: JSON.stringify(payload) }),

  createSummary: (payload) =>
    request('/summaries', { method: 'POST', body: JSON.stringify(payload) }),
  listSummaries: () => request('/summaries'),
  getSummary: (id) => request(`/summaries/${id}`),
  downloadSummaryCsv: async (id) => {
    const res = await request(`/summaries/${id}/download`);
    return res.blob();
  },

  listAdminJobs: (status) =>
    request(`/admin/jobs${status ? `?status=${encodeURIComponent(status)}` : ''}`),
  retryAdminJob: (id) => request(`/admin/jobs/${id}/retry`, { method: 'POST' }),
  listAdminUsers: () => request('/admin/users'),
  createAdminUser: (payload) =>
    request('/admin/users', { method: 'POST', body: JSON.stringify(payload) }),
  updateAdminUser: (id, payload) =>
    request(`/admin/users/${id}`, { method: 'PUT', body: JSON.stringify(payload) }),
  deleteAdminUser: (id) => request(`/admin/users/${id}`, { method: 'DELETE' }),
  getAdminIncome: () => request('/admin/income'),
  updateAdminIncome: (totalIncome) =>
    request('/admin/income', { method: 'PUT', body: JSON.stringify({ totalIncome }) }),
};
