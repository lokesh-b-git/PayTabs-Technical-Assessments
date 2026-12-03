const SESSION_KEY = 'bts_auth_session';

export class ApiError extends Error {
  constructor(status, message, data = null) {
    super(message);
    this.status = status;
    this.data = data;
  }
}

let unauthorizedHandler = null;

export function setUnauthorizedHandler(handler) {
  unauthorizedHandler = handler;
}

export function getStoredSession() {
  try {
    const raw = sessionStorage.getItem(SESSION_KEY);
    if (!raw) return null;
    const parsed = JSON.parse(raw);
    if (!parsed || !parsed.token || !parsed.role) return null;
    return parsed;
  } catch {
    return null;
  }
}

export function saveSession(authData) {
  const session = {
    token: authData.token,
    username: authData.username,
    role: authData.role,
    customer_id: authData.customer_id || null,
  };
  sessionStorage.setItem(SESSION_KEY, JSON.stringify(session));
  return session;
}

export function clearSession() {
  sessionStorage.removeItem(SESSION_KEY);
}

async function apiRequest(path, options = {}) {
  const session = getStoredSession();
  const headers = {
    'Content-Type': 'application/json',
    ...(options.headers || {}),
  };

  if (session?.token && !options.skipAuth) {
    headers.Authorization = `Bearer ${session.token}`;
  }

  let response;
  try {
    response = await fetch(path, {
      ...options,
      headers,
    });
  } catch {
    throw new ApiError(0, 'Unable to reach the banking server. Please ensure backend services are running.');
  }

  let data = null;
  const contentType = response.headers.get('content-type') || '';
  if (contentType.includes('application/json')) {
    try {
      data = await response.json();
    } catch {
      data = null;
    }
  }

  if (response.status === 401) {
    if (!options.skipAuth) {
      clearSession();
      if (unauthorizedHandler) {
        unauthorizedHandler('Your session has expired or is unauthorized. Please sign in again.');
      }
    }
    throw new ApiError(401, data?.message || 'Invalid credentials or unauthorized access.', data);
  }

  if (response.status === 403) {
    throw new ApiError(403, data?.message || 'Access denied: you do not have permission for this resource.', data);
  }

  if (!response.ok) {
    throw new ApiError(
      response.status,
      data?.message || `Request failed with status ${response.status}`,
      data
    );
  }

  return data;
}

export async function loginUser(username, password) {
  return apiRequest('/auth/login', {
    method: 'POST',
    skipAuth: true,
    body: JSON.stringify({ username, password }),
  });
}

export async function getAdminDashboard() {
  return apiRequest('/admin/dashboard');
}

function buildQueryString(params = {}) {
  const query = new URLSearchParams();
  Object.entries(params).forEach(([key, value]) => {
    if (value !== undefined && value !== null && String(value).trim() !== '') {
      query.set(key, String(value).trim());
    }
  });
  const qs = query.toString();
  return qs ? `?${qs}` : '';
}

export async function getAdminTransactions(params = {}) {
  return apiRequest(`/admin/transactions${buildQueryString(params)}`);
}

export async function getAdminTransactionById(transactionId) {
  return apiRequest(`/admin/transactions/${encodeURIComponent(transactionId)}`);
}

export async function getCustomerAccount() {
  return apiRequest('/customer/account');
}

export async function getCustomerTransactions(params = {}) {
  return apiRequest(`/customer/transactions${buildQueryString(params)}`);
}

export async function submitCustomerTopUp({ card_number, pin, amount }) {
  return apiRequest('/customer/topup', {
    method: 'POST',
    body: JSON.stringify({ card_number, pin, amount }),
  });
}
