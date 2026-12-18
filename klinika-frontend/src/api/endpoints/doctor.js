import { api, downloadFile } from '../client.js'
import { labForm } from './forms.js'

/** Shifokor paneli va laboratoriya. */
export const doctorPanelApi = {
  appointments: (from, to) => api('/api/doctor/appointments', { params: { from, to } }),
  history: (params) => api('/api/doctor/appointments/history', { params }),
  confirm: (id) => api(`/api/doctor/appointments/${id}/confirm`, { method: 'PATCH' }),
  complete: (id) => api(`/api/doctor/appointments/${id}/complete`, { method: 'PATCH' }),
  noShow: (id) => api(`/api/doctor/appointments/${id}/no-show`, { method: 'PATCH' }),
  call: (id) => api(`/api/doctor/appointments/${id}/call`, { method: 'PATCH' }),
  schedule: () => api('/api/doctor/schedule'),
  // Jadvalni shifokor o'zi o'zgartirmaydi: administratorga so'rov yuboradi
  saveSchedule: (days) => api('/api/doctor/requests/schedule', { method: 'POST', body: { days } }),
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
  addTimeOff: (data) => api('/api/doctor/requests/time-off', { method: 'POST', body: data }),
  requests: () => api('/api/doctor/requests'),
  cancelRequest: (id) => api(`/api/doctor/requests/${id}`, { method: 'DELETE' }),
  // 6-bosqich: ma'lumotnoma, yo'llanma, sog'liq profili
  certificates: (appointmentId) => api(`/api/doctor/appointments/${appointmentId}/certificates`),
  issueCertificate: (appointmentId, data) =>
    api(`/api/doctor/appointments/${appointmentId}/certificates`, { method: 'POST', body: data }),
  certificatePdf: (c) => downloadFile(`/api/doctor/certificates/${c.id}/pdf`, `malumotnoma-${c.number}.pdf`),
  revokeCertificate: (id, reason) => api(`/api/doctor/certificates/${id}/revoke`, { method: 'POST', body: { reason } }),
  referrals: (appointmentId) => api(`/api/doctor/appointments/${appointmentId}/referrals`),
  createReferral: (appointmentId, data) =>
    api(`/api/doctor/appointments/${appointmentId}/referrals`, { method: 'POST', body: data }),
  cancelReferral: (id) => api(`/api/doctor/referrals/${id}`, { method: 'DELETE' }),
  healthProfile: (patientId, memberId) =>
    api(`/api/doctor/patients/${patientId}/health-profile`, { params: { familyMemberId: memberId } }),
  saveHealthProfile: (patientId, memberId, data) =>
    api(`/api/doctor/patients/${patientId}/health-profile`, { method: 'PUT', params: { familyMemberId: memberId }, body: data }),
}

/** Laborant: shifokor buyurtgan tahlillar navbati. */
export const labApi = {
  queue: () => api('/api/lab/orders'),
  done: () => api('/api/lab/orders/done'),
  cancelled: () => api('/api/lab/orders/cancelled'),
  cancel: (id, reason) => api(`/api/lab/orders/${id}/cancel`, { method: 'POST', body: { reason } }),
  start: (id) => api(`/api/lab/orders/${id}/start`, { method: 'PATCH' }),
  saveValues: (id, values, finish) => api(`/api/lab/orders/${id}/values`, { method: 'POST', body: { values, finish } }),
  values: (id) => api(`/api/lab/orders/${id}/values`),
  uploadResult: (id, title, file, finish) => {
    const form = labForm(title, file)
    form.append('finish', finish ? 'true' : 'false')
    return api(`/api/lab/orders/${id}/result`, { method: 'POST', form })
  },
}
