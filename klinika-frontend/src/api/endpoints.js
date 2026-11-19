import { api, downloadFile } from './client.js'

// Backenddagi har bir endpoint uchun bitta funksiya.

export const authApi = {
  login: (email, password) => api('/api/auth/login', { method: 'POST', body: { email, password } }),
  register: (data) => api('/api/auth/register', { method: 'POST', body: data }),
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

/** Fayl yuklash uchun FormData: nom va faylning o'zi. */
function labForm(title, file) {
  const form = new FormData()
  form.append('title', title)
  form.append('file', file)
  return form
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
  book: (doctorId, serviceId, startAt, familyMemberId = null) =>
    api('/api/appointments', { method: 'POST', body: { doctorId, serviceId, startAt, familyMemberId } }),
  waitlist: () => api('/api/appointments/waitlist'),
  joinWaitlist: (doctorId, date) => api('/api/appointments/waitlist', { method: 'POST', body: { doctorId, date } }),
  leaveWaitlist: (id) => api(`/api/appointments/waitlist/${id}`, { method: 'DELETE' }),
  labResults: () => api('/api/appointments/lab-results'),
  labFile: (r) => downloadFile(`/api/appointments/lab-results/${r.id}/file`, r.fileName),
  my: (scope, page) => api('/api/appointments/my', { params: { scope, page, size: 10 } }),
  cancel: (id) => api(`/api/appointments/${id}/cancel`, { method: 'PATCH' }),
  review: (id, rating, comment) => api(`/api/appointments/${id}/review`, { method: 'POST', body: { rating, comment } }),
  records: () => api('/api/appointments/records'),
  invoices: () => api('/api/appointments/invoices'),
  orders: () => api('/api/appointments/orders'),
  followUps: () => api('/api/appointments/follow-ups'),
  medications: () => api('/api/appointments/medications'),
  setMedication: (id, enabled) => api(`/api/appointments/medications/${id}`, { method: 'PATCH', params: { enabled } }),
  labValues: () => api('/api/appointments/lab-values'),
  chat: (id) => api(`/api/appointments/${id}/chat`),
  sendChat: (id, body) => api(`/api/appointments/${id}/chat`, { method: 'POST', body: { body } }),
  chatUnread: () => api('/api/appointments/chat/unread'),
  surveys: () => api('/api/appointments/surveys'),
  submitSurvey: (id, score, comment) => api(`/api/appointments/${id}/survey`, { method: 'POST', body: { score, comment } }),
  receipt: (id) => downloadFile(`/api/appointments/invoices/${id}/receipt`, `baxamed-chek-${id}.pdf`),
  recordPdf: (id) => downloadFile(`/api/appointments/${id}/record/pdf`, `baxamed-retsept-${id}.pdf`),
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
  record: (id) => api(`/api/doctor/appointments/${id}/record`),
  saveRecord: (id, data) => api(`/api/doctor/appointments/${id}/record`, { method: 'PUT', body: data }),
  recordPdf: (id) => downloadFile(`/api/doctor/appointments/${id}/record/pdf`, `baxamed-retsept-${id}.pdf`),
  recordRevisions: (id) => api(`/api/doctor/appointments/${id}/record/revisions`),
  patientRecords: (patientId, memberId) => api(`/api/doctor/patients/${patientId}/records`, { params: { memberId } }),
  labResults: (patientId, memberId) => api(`/api/doctor/patients/${patientId}/lab-results`, { params: { memberId } }),
  uploadLab: (appointmentId, title, file) =>
    api(`/api/doctor/appointments/${appointmentId}/lab-results`, { method: 'POST', form: labForm(title, file) }),
  labFile: (r) => downloadFile(`/api/doctor/lab-results/${r.id}/file`, r.fileName),
  removeLab: (id) => api(`/api/doctor/lab-results/${id}`, { method: 'DELETE' }),
  orders: (appointmentId) => api(`/api/doctor/appointments/${appointmentId}/orders`),
  createOrder: (appointmentId, data) =>
    api(`/api/doctor/appointments/${appointmentId}/orders`, { method: 'POST', body: data }),
  cancelOrder: (id) => api(`/api/doctor/orders/${id}/cancel`, { method: 'PATCH' }),
  followUps: () => api('/api/doctor/follow-ups'),
  setFollowUp: (appointmentId, data) =>
    api(`/api/doctor/appointments/${appointmentId}/follow-up`, { method: 'PUT', body: data }),
  removeFollowUp: (appointmentId) => api(`/api/doctor/appointments/${appointmentId}/follow-up`, { method: 'DELETE' }),
  earnings: (from, to) => api('/api/doctor/earnings', { params: { from, to } }),
  nps: (from, to) => api('/api/doctor/nps', { params: { from, to } }),
  templates: () => api('/api/doctor/templates'),
  createTemplate: (data) => api('/api/doctor/templates', { method: 'POST', body: data }),
  updateTemplate: (id, data) => api(`/api/doctor/templates/${id}`, { method: 'PUT', body: data }),
  removeTemplate: (id) => api(`/api/doctor/templates/${id}`, { method: 'DELETE' }),
  chat: (id) => api(`/api/doctor/appointments/${id}/chat`),
  sendChat: (id, body) => api(`/api/doctor/appointments/${id}/chat`, { method: 'POST', body: { body } }),
  chatUnread: () => api('/api/doctor/chat/unread'),
  labValues: (patientId, memberId) => api(`/api/doctor/patients/${patientId}/lab-values`, { params: { memberId } }),
  icd10: (q) => api('/api/doctor/icd10', { params: { q } }),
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
  deleteReview: (id) => api(`/api/admin/reviews/${id}`, { method: 'DELETE' }),
  audit: (params) => api('/api/admin/audit', { params }),
  rooms: () => api('/api/admin/rooms'),
  createRoom: (data) => api('/api/admin/rooms', { method: 'POST', body: data }),
  updateRoom: (id, data) => api(`/api/admin/rooms/${id}`, { method: 'PUT', body: data }),
  removeRoom: (id) => api(`/api/admin/rooms/${id}`, { method: 'DELETE' }),
  createLaborant: (data) => api('/api/admin/users/laborants', { method: 'POST', body: data }),
  report: (from, to) => api('/api/admin/reports', { params: { from, to } }),
  exportReport: (type, from, to) =>
    downloadFile(`/api/admin/reports/export?type=${type}${from ? `&from=${from}` : ''}${to ? `&to=${to}` : ''}`,
      `hisobot-${type}.csv`),
  payroll: (from, to) => api('/api/admin/payroll', { params: { from, to } }),
  setCommission: (doctorId, percent) =>
    api(`/api/admin/payroll/doctors/${doctorId}/commission`, { method: 'PUT', body: { percent } }),
  exportPayroll: (from, to) =>
    downloadFile(`/api/admin/payroll/export?${from ? `from=${from}&` : ''}${to ? `to=${to}` : ''}`, 'ish-haqi.csv'),
  nps: (from, to) => api('/api/admin/nps', { params: { from, to } }),
  serviceRates: () => api('/api/admin/payroll/services'),
  setServiceCommission: (id, percent) =>
    api(`/api/admin/payroll/services/${id}/commission`, { method: 'PUT', body: { percent } }),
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
}

/** Laborant: shifokor buyurtgan tahlillar navbati. */
export const labApi = {
  queue: () => api('/api/lab/orders'),
  done: () => api('/api/lab/orders/done'),
  start: (id) => api(`/api/lab/orders/${id}/start`, { method: 'PATCH' }),
  saveValues: (id, values, finish) => api(`/api/lab/orders/${id}/values`, { method: 'POST', body: { values, finish } }),
  values: (id) => api(`/api/lab/orders/${id}/values`),
  uploadResult: (id, title, file, finish) => {
    const form = labForm(title, file)
    form.append('finish', finish ? 'true' : 'false')
    return api(`/api/lab/orders/${id}/result`, { method: 'POST', form })
  },
}

export const queueApi = {
  board: () => api('/api/queue/board'),
  waits: () => api('/api/queue/waits'),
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

/**
 * Admin bitta shifokorning jadvali va ta'tillarini boshqaradi.
 * Shakli doctorPanelApi bilan bir xil, shuning uchun bir xil komponentlar ikkala joyda ishlaydi.
 */
export const adminScheduleApi = (doctorId) => ({
  schedule: () => api(`/api/admin/doctors/${doctorId}/schedule`),
  saveSchedule: (days) => api(`/api/admin/doctors/${doctorId}/schedule`, { method: 'PUT', body: { days } }),
  timeOff: () => api(`/api/admin/doctors/${doctorId}/time-off`),
  addTimeOff: (data) => api(`/api/admin/doctors/${doctorId}/time-off`, { method: 'POST', body: data }),
  removeTimeOff: (id) => api(`/api/admin/doctors/${doctorId}/time-off/${id}`, { method: 'DELETE' }),
})
