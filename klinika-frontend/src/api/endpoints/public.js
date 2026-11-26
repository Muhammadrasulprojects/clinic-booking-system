import { api } from '../client.js'

/** Ochiq ma'lumot: mutaxassisliklar, shifokorlar, navbat tablosi. */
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

export const queueApi = {
  board: () => api('/api/queue/board'),
  waits: () => api('/api/queue/waits'),
}
