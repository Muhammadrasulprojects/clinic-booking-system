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
  slots: (id, date, serviceId) => api(`/api/doctors/${id}/slots`, { params: { date, serviceId } }),
  services: (id) => api(`/api/doctors/${id}/services`),
  reviews: (id, page) => api(`/api/doctors/${id}/reviews`, { params: { page, size: 5 } }),
}

export const appointmentApi = {
  book: (doctorId, serviceId, startAt) =>
    api('/api/appointments', { method: 'POST', body: { doctorId, serviceId, startAt } }),
  my: (scope, page) => api('/api/appointments/my', { params: { scope, page, size: 10 } }),
  cancel: (id) => api(`/api/appointments/${id}/cancel`, { method: 'PATCH' }),
  review: (id, rating, comment) => api(`/api/appointments/${id}/review`, { method: 'POST', body: { rating, comment } }),
  reschedule: (id, startAt) => api(`/api/appointments/${id}/reschedule`, { method: 'PATCH', body: { startAt } }),
}

export const doctorPanelApi = {
  appointments: (from, to) => api('/api/doctor/appointments', { params: { from, to } }),
  confirm: (id) => api(`/api/doctor/appointments/${id}/confirm`, { method: 'PATCH' }),
  complete: (id) => api(`/api/doctor/appointments/${id}/complete`, { method: 'PATCH' }),
  noShow: (id) => api(`/api/doctor/appointments/${id}/no-show`, { method: 'PATCH' }),
  call: (id) => api(`/api/doctor/appointments/${id}/call`, { method: 'PATCH' }),
  schedule: () => api('/api/doctor/schedule'),
  saveSchedule: (days) => api('/api/doctor/schedule', { method: 'PUT', body: { days } }),
  saveNote: (id, note) => api(`/api/doctor/appointments/${id}/note`, { method: 'PATCH', body: { note } }),
  patientHistory: (patientId) => api(`/api/doctor/patients/${patientId}/history`),
  timeOff: () => api('/api/doctor/time-off'),
  addTimeOff: (data) => api('/api/doctor/time-off', { method: 'POST', body: data }),
  removeTimeOff: (id) => api(`/api/doctor/time-off/${id}`, { method: 'DELETE' }),
}

export const adminApi = {
  doctors: (params) => api('/api/admin/doctors', { params }),
  createDoctor: (data) => api('/api/admin/doctors', { method: 'POST', body: data }),
  updateDoctor: (id, data) => api(`/api/admin/doctors/${id}`, { method: 'PUT', body: data }),
  deactivateDoctor: (id) => api(`/api/admin/doctors/${id}`, { method: 'DELETE' }),
  appointments: (params) => api('/api/admin/appointments', { params }),
  users: (params) => api('/api/admin/users', { params }),
  stats: (from, to) => api('/api/admin/stats', { params: { from, to } }),
  blockUser: (id) => api(`/api/admin/users/${id}/block`, { method: 'PATCH' }),
  unblockUser: (id) => api(`/api/admin/users/${id}/unblock`, { method: 'PATCH' }),
  createReceptionist: (data) => api('/api/admin/users/receptionists', { method: 'POST', body: data }),
  services: (doctorId) => api(`/api/admin/doctors/${doctorId}/services`),
  createService: (doctorId, data) => api(`/api/admin/doctors/${doctorId}/services`, { method: 'POST', body: data }),
  updateService: (id, data) => api(`/api/admin/services/${id}`, { method: 'PUT', body: data }),
  setServiceActive: (id, active) =>
    api(`/api/admin/services/${id}/${active ? 'activate' : 'deactivate'}`, { method: 'PATCH' }),
}

export const receptionApi = {
  appointments: (date, doctorId) => api('/api/reception/appointments', { params: { date, doctorId } }),
  book: (data) => api('/api/reception/appointments', { method: 'POST', body: data }),
  cancel: (id) => api(`/api/reception/appointments/${id}/cancel`, { method: 'PATCH' }),
  checkIn: (id) => api(`/api/reception/appointments/${id}/check-in`, { method: 'PATCH' }),
  searchPatients: (q) => api('/api/reception/patients', { params: { q } }),
  createPatient: (data) => api('/api/reception/patients', { method: 'POST', body: data }),
}

export const queueApi = {
  board: () => api('/api/queue/board'),
}
