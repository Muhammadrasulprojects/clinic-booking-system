import { api, downloadFile } from '../client.js'

/** Bemor kabineti: qabullar, natijalar, kalendar va tibbiy ko'chirma. */
/** Telefon kalendari va tibbiy ko'chirma. */
export const portalApi = {
  calendar: () => api('/api/me/calendar'),
  newCalendarLink: () => api('/api/me/calendar', { method: 'POST' }),
  disableCalendar: () => api('/api/me/calendar', { method: 'DELETE' }),
  appointmentIcs: (id) => downloadFile(`/api/appointments/${id}/calendar.ics`, `baxamed-qabul-${id}.ics`),
  medicalSummary: ({ familyMemberId, from, to, attachments }) => {
    const q = new URLSearchParams()
    if (familyMemberId) q.set('familyMemberId', familyMemberId)
    if (from) q.set('from', from)
    if (to) q.set('to', to)
    q.set('attachments', attachments ? 'true' : 'false')
    return downloadFile(`/api/appointments/medical-summary.pdf?${q}`, 'baxamed-tibbiy-kochirma.pdf')
  },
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
  invoice: (id) => api(`/api/appointments/invoices/${id}`),
  orders: () => api('/api/appointments/orders'),
  followUps: () => api('/api/appointments/follow-ups'),
  medications: () => api('/api/appointments/medications'),
  setMedication: (id, enabled) => api(`/api/appointments/medications/${id}`, { method: 'PATCH', params: { enabled } }),
  /** 16.10: dozani "ichdim" deb belgilash (bugun yoki kecha). */
  markIntake: (id, date, time, taken) =>
    api(`/api/appointments/medications/${id}/intakes`, { method: 'PUT', body: { date, time, taken } }),
  labValues: () => api('/api/appointments/lab-values'),
  chat: (id) => api(`/api/appointments/${id}/chat`),
  sendChat: (id, body) => api(`/api/appointments/${id}/chat`, { method: 'POST', body: { body } }),
  chatUnread: () => api('/api/appointments/chat/unread'),
  surveys: () => api('/api/appointments/surveys'),
  submitSurvey: (id, score, comment) => api(`/api/appointments/${id}/survey`, { method: 'POST', body: { score, comment } }),
  receipt: (id) => downloadFile(`/api/appointments/invoices/${id}/receipt`, `baxamed-kvitansiya-${id}.pdf`),
  recordPdf: (id) => downloadFile(`/api/appointments/${id}/record/pdf`, `baxamed-retsept-${id}.pdf`),
  healthProfile: (memberId) => api('/api/appointments/health-profile', { params: { familyMemberId: memberId } }),
  saveHealthProfile: (memberId, data) =>
    api('/api/appointments/health-profile', { method: 'PUT', params: { familyMemberId: memberId }, body: data }),
  certificates: () => api('/api/appointments/certificates'),
  certificatePdf: (c) => downloadFile(`/api/appointments/certificates/${c.id}/pdf`, `malumotnoma-${c.number}.pdf`),
  referrals: () => api('/api/appointments/referrals'),
  invite: () => api('/api/appointments/invite'),
  reschedule: (id, startAt) => api(`/api/appointments/${id}/reschedule`, { method: 'PATCH', body: { startAt } }),
}
