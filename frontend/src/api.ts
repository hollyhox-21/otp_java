import type { Channel, GenerateResult, OtpConfig, Role, User } from './types'

/** Error carrying the HTTP status and the backend's `{error}` message. */
export class ApiError extends Error {
  status: number
  constructor(status: number, message: string) {
    super(message)
    this.status = status
  }
}

const TOKEN_KEY = 'otp_admin_token'

export const tokenStore = {
  get: () => localStorage.getItem(TOKEN_KEY),
  set: (token: string) => localStorage.setItem(TOKEN_KEY, token),
  clear: () => localStorage.removeItem(TOKEN_KEY),
}

/** Optional callback invoked on any 401, so the app can force a logout. */
let onUnauthorized: (() => void) | null = null
export function setUnauthorizedHandler(fn: () => void) {
  onUnauthorized = fn
}

async function request<T>(path: string, options: RequestInit = {}): Promise<T> {
  const headers = new Headers(options.headers)
  const token = tokenStore.get()
  if (token) headers.set('Authorization', `Bearer ${token}`)
  if (options.body) headers.set('Content-Type', 'application/json')

  const res = await fetch(path, { ...options, headers })

  if (res.status === 401) {
    onUnauthorized?.()
  }

  const text = await res.text()
  const data = text ? JSON.parse(text) : null

  if (!res.ok) {
    const message = (data && data.error) || `Request failed (${res.status})`
    throw new ApiError(res.status, message)
  }
  return data as T
}

export const api = {
  login: (login: string, password: string) =>
    request<{ token: string }>('/api/auth/login', {
      method: 'POST',
      body: JSON.stringify({ login, password }),
    }),

  register: (login: string, password: string, role: Role = 'USER') =>
    request<{ id: number; login: string; role: Role }>('/api/auth/register', {
      method: 'POST',
      body: JSON.stringify({ login, password, role }),
    }),

  getConfig: () => request<OtpConfig>('/api/admin/otp-config'),

  updateConfig: (codeLength: number, ttlSeconds: number) =>
    request<OtpConfig>('/api/admin/otp-config', {
      method: 'PUT',
      body: JSON.stringify({ codeLength, ttlSeconds }),
    }),

  listUsers: () => request<User[]>('/api/admin/users'),

  deleteUser: (id: number) =>
    request<void>(`/api/admin/users/${id}`, { method: 'DELETE' }),

  // --- user API (works with any authenticated token, including admin's) ---

  generateOtp: (operationId: string, channel: Channel, recipient: string) =>
    request<GenerateResult>('/api/otp/generate', {
      method: 'POST',
      body: JSON.stringify({
        operationId: operationId || null,
        channel,
        recipient: recipient || null,
      }),
    }),

  validateOtp: (operationId: string, code: string) =>
    request<{ status: string }>('/api/otp/validate', {
      method: 'POST',
      body: JSON.stringify({ operationId: operationId || null, code }),
    }),
}
