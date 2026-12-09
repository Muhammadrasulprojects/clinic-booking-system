import { api } from '../client.js'

/** Kirish, xavfsizlik, profil va oila a'zolari. */
export const authApi = {
  login: (email, password, remember = true) =>
    api('/api/auth/login', { method: 'POST', body: { email, password, remember } }),
  twoFactor: (challenge, code) => api('/api/auth/2fa', { method: 'POST', body: { challenge, code } }),
  demoInfo: () => api('/api/auth/demo'),
  recovery: () => api('/api/auth/recovery'),
  demoLogin: (role) => api('/api/auth/demo', { method: 'POST', body: { role } }),
  register: (data) => api('/api/auth/register', { method: 'POST', body: data }),
  logout: () => api('/api/auth/logout', { method: 'POST' }),
  forgotPassword: (email) => api('/api/auth/forgot-password', { method: 'POST', body: { email } }),
  resetValid: (token) => api(`/api/auth/reset-password/${encodeURIComponent(token)}`),
  verifyEmail: (email, code) => api('/api/auth/verify-email', { method: 'POST', body: { email, code } }),
  resendVerification: (email) => api('/api/auth/verify-email/resend', { method: 'POST', body: { email } }),
  resetPassword: (token, password) => api('/api/auth/reset-password', { method: 'POST', body: { token, password } }),
}

/** Profildagi "Xavfsizlik": parol, seanslar, ikki bosqichli kirish. */
export const securityApi = {
  changePassword: (currentPassword, newPassword) =>
    api('/api/auth/password', { method: 'PUT', body: { currentPassword, newPassword } }),
  sessions: () => api('/api/auth/sessions'),
  revokeSession: (id) => api(`/api/auth/sessions/${id}`, { method: 'DELETE' }),
  logoutAll: () => api('/api/auth/sessions/logout-all', { method: 'POST' }),
  twoFactor: () => api('/api/me/2fa'),
  setupTwoFactor: () => api('/api/me/2fa/setup', { method: 'POST' }),
  enableTwoFactor: (code) => api('/api/me/2fa/enable', { method: 'POST', body: { code } }),
  disableTwoFactor: (password, code) => api('/api/me/2fa/disable', { method: 'POST', body: { password, code } }),
  newRecoveryCodes: (code) => api('/api/me/2fa/recovery-codes', { method: 'POST', body: { code } }),
}

export const profileApi = {
  me: () => api('/api/me'),
  update: (data) => api('/api/me', { method: 'PUT', body: data }),
  setLang: (lang) => api('/api/me/lang', { method: 'PUT', body: { lang } }),
  telegram: () => api('/api/me/telegram'),
  telegramLink: () => api('/api/me/telegram/link', { method: 'POST' }),
  telegramUnlink: () => api('/api/me/telegram', { method: 'DELETE' }),
}

export const familyApi = {
  list: () => api('/api/me/family'),
  create: (data) => api('/api/me/family', { method: 'POST', body: data }),
  update: (id, data) => api(`/api/me/family/${id}`, { method: 'PUT', body: data }),
  remove: (id) => api(`/api/me/family/${id}`, { method: 'DELETE' }),
}

export const verifyApi = {
  check: (token) => api(`/api/verify/${encodeURIComponent(token)}`),
}
