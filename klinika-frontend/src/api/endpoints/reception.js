import { api, downloadFile } from '../client.js'
import { labForm } from './forms.js'

/** Registratura, kassa, CRM, promo-kodlar, ombor, o'zgartirish so'rovlari. */
export const requestApi = {
  list: (status) => api('/api/admin/requests', { params: { status } }),
  count: () => api('/api/admin/requests/count'),
  approve: (id, cancelExisting, note) =>
    api(`/api/admin/requests/${id}/approve`, { method: 'POST', body: { cancelExisting, note: note || null } }),
  reject: (id, note) => api(`/api/admin/requests/${id}/reject`, { method: 'POST', body: { note } }),
}

export const promoApi = {
  list: () => api('/api/admin/promos'),
  create: (data) => api('/api/admin/promos', { method: 'POST', body: data }),
  update: (id, data) => api(`/api/admin/promos/${id}`, { method: 'PUT', body: data }),
  apply: (invoiceId, code) => api(`/api/reception/invoices/${invoiceId}/promo`, { method: 'POST', body: { code } }),
  remove: (invoiceId) => api(`/api/reception/invoices/${invoiceId}/promo`, { method: 'DELETE' }),
}

export const crmApi = {
  summary: (lapsedDays) => api('/api/reception/crm/summary', { params: { lapsedDays } }),
  segment: (key, lapsedDays, withDone = false) => api(`/api/reception/crm/segments/${key}`, { params: { lapsedDays, withDone } }),
  contacts: (patientId) => api(`/api/reception/crm/patients/${patientId}/contacts`),
  log: (data) => api('/api/reception/crm/contacts', { method: 'POST', body: data }),
  message: (data) => api('/api/reception/crm/messages', { method: 'POST', body: data }),
  referrals: () => api('/api/reception/referrals'),
}

export const receptionApi = {
  appointments: (date, doctorId) => api('/api/reception/appointments', { params: { date, doctorId } }),
  book: (data) => api('/api/reception/appointments', { method: 'POST', body: data }),
  cancel: (id) => api(`/api/reception/appointments/${id}/cancel`, { method: 'PATCH' }),
  checkIn: (id) => api(`/api/reception/appointments/${id}/check-in`, { method: 'PATCH' }),
  uploadLab: (appointmentId, title, file) =>
    api(`/api/reception/appointments/${appointmentId}/lab-results`, { method: 'POST', form: labForm(title, file) }),
  invoices: (date) => api('/api/reception/invoices', { params: { date } }),
  debts: () => api('/api/reception/invoices/debts'),
  invoice: (id) => api(`/api/reception/invoices/${id}`),
  createInvoice: (data) => api('/api/reception/invoices', { method: 'POST', body: data }),
  pay: (id, data) => api(`/api/reception/invoices/${id}/payments`, { method: 'POST', body: data }),
  cancelInvoice: (id) => api(`/api/reception/invoices/${id}/cancel`, { method: 'PATCH' }),
  cash: (date) => api('/api/reception/cash', { params: { date } }),
  refund: (id, data) => api(`/api/reception/invoices/${id}/refunds`, { method: 'POST', body: data }),
  receipt: (id) => downloadFile(`/api/reception/invoices/${id}/receipt`, `baxamed-chek-${id}.pdf`),
  currentShift: () => api('/api/reception/shifts/current'),
  openShift: (openingCash) => api('/api/reception/shifts/open', { method: 'POST', body: { openingCash } }),
  closeShift: (id, countedCash, note) =>
    api(`/api/reception/shifts/${id}/close`, { method: 'POST', body: { countedCash, note } }),
  shifts: (from, to) => api('/api/reception/shifts', { params: { from, to } }),
  searchPatients: (q) => api('/api/reception/patients', { params: { q } }),
  createPatient: (data) => api('/api/reception/patients', { method: 'POST', body: data }),
  patientTempPassword: (id) => api(`/api/reception/patients/${id}/temp-password`, { method: 'POST' }),
  family: (id) => api(`/api/reception/patients/${id}/family`),
  addFamily: (id, data) => api(`/api/reception/patients/${id}/family`, { method: 'POST', body: data }),
  updateFamily: (id, memberId, data) => api(`/api/reception/patients/${id}/family/${memberId}`, { method: 'PUT', body: data }),
}

/** Bemor kartasi: barcha xodimlar (shifokor, registrator, laborant, admin). Har bir ochilish jurnalga yoziladi. */
export const staffApi = {
  searchPatients: (q) => api('/api/staff/patients', { params: { q } }),
  card: (id, memberId) => api(`/api/staff/patients/${id}/card`, { params: { memberId } }),
  labFile: (r) => downloadFile(`/api/staff/lab-results/${r.id}/file`, r.fileName),
}

/** Ombor: katalog, kirim, berish, hisobdan chiqarish. */
export const stockApi = {
  items: (onlyActive = true) => api('/api/stock/items', { params: { onlyActive } }),
  alerts: () => api('/api/stock/alerts'),
  pending: () => api('/api/stock/pending'),
  dispenseAppointment: (appointmentId) => api(`/api/stock/pending/${appointmentId}/dispense`, { method: 'POST' }),
  reorder: () => api('/api/stock/reorder'),
  batches: (itemId) => api(`/api/stock/items/${itemId}/batches`),
  movements: (itemId, limit = 50) => api('/api/stock/movements', { params: { itemId, limit } }),
  createItem: (data) => api('/api/stock/items', { method: 'POST', body: data }),
  updateItem: (id, data) => api(`/api/stock/items/${id}`, { method: 'PUT', body: data }),
  receive: (id, data) => api(`/api/stock/items/${id}/receipts`, { method: 'POST', body: data }),
  dispense: (data) => api('/api/stock/dispense', { method: 'POST', body: data }),
  writeOff: (batchId, data) => api(`/api/stock/batches/${batchId}/write-off`, { method: 'POST', body: data }),
  adjust: (batchId, data) => api(`/api/stock/batches/${batchId}/adjust`, { method: 'POST', body: data }),
}
