import { api } from './client.js'

// Backenddagi har bir endpoint uchun bitta funksiya.

export const authApi = {
  login: (email, password) => api('/api/auth/login', { method: 'POST', body: { email, password } }),
  register: (data) => api('/api/auth/register', { method: 'POST', body: data }),
}

export const profileApi = {
  me: () => api('/api/me'),
  update: (data) => api('/api/me', { method: 'PUT', body: data }),
}

export const specialtyApi = {
  list: () => api('/api/specialties'),
  create: (name) => api('/api/admin/specialties', { method: 'POST', body: { name } }),
  update: (id, name) => api(`/api/admin/specialties/${id}`, { method: 'PUT', body: { name } }),
  remove: (id) => api(`/api/admin/specialties/${id}`, { method: 'DELETE' }),
}

export const doctorApi = {
  list: (params) => api('/api/doctors', { params }),
  get: (id) => api(`/api/doctors/${id}`),
  slots: (id, date) => api(`/api/doctors/${id}/slots`, { params: { date } }),
}

export const appointmentApi = {
  book: (doctorId, startAt) => api('/api/appointments', { method: 'POST', body: { doctorId, startAt } }),
  my: (scope, page) => api('/api/appointments/my', { params: { scope, page, size: 10 } }),
  cancel: (id) => api(`/api/appointments/${id}/cancel`, { method: 'PATCH' }),
}

export const doctorPanelApi = {
  appointments: (from, to) => api('/api/doctor/appointments', { params: { from, to } }),
  confirm: (id) => api(`/api/doctor/appointments/${id}/confirm`, { method: 'PATCH' }),
  complete: (id) => api(`/api/doctor/appointments/${id}/complete`, { method: 'PATCH' }),
  noShow: (id) => api(`/api/doctor/appointments/${id}/no-show`, { method: 'PATCH' }),
  schedule: () => api('/api/doctor/schedule'),
  saveSchedule: (days) => api('/api/doctor/schedule', { method: 'PUT', body: { days } }),
}

export const adminApi = {
  doctors: (params) => api('/api/admin/doctors', { params }),
  createDoctor: (data) => api('/api/admin/doctors', { method: 'POST', body: data }),
  updateDoctor: (id, data) => api(`/api/admin/doctors/${id}`, { method: 'PUT', body: data }),
  deactivateDoctor: (id) => api(`/api/admin/doctors/${id}`, { method: 'DELETE' }),
  appointments: (params) => api('/api/admin/appointments', { params }),
}
