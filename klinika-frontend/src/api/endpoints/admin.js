import { api, downloadFile } from '../client.js'
import { worldParams, worldQuery } from '../../utils/reportWorld.js'

/** Admin paneli: shifokorlar, akkauntlar, hisobotlar, jurnal, tizim. */
export const adminApi = {
  doctors: (params) => api('/api/admin/doctors', { params }),
  createDoctor: (data) => api('/api/admin/doctors', { method: 'POST', body: data }),
  updateDoctor: (id, data) => api(`/api/admin/doctors/${id}`, { method: 'PUT', body: data }),
  deactivateDoctor: (id) => api(`/api/admin/doctors/${id}`, { method: 'DELETE' }),
  /** 16.9: shifokor rasmi (brauzer kichraytirib, kvadrat JPEG qilib yuboradi). */
  uploadDoctorPhoto: (id, blob) => {
    const form = new FormData()
    form.append('file', blob, 'photo.jpg')
    return api(`/api/admin/doctors/${id}/photo`, { method: 'POST', form })
  },
  removeDoctorPhoto: (id) => api(`/api/admin/doctors/${id}/photo`, { method: 'DELETE' }),
  appointments: (params) => api('/api/admin/appointments', { params }),
  certificates: (params) => api('/api/admin/certificates', { params }),
  certificatePdf: (c) => downloadFile(`/api/admin/certificates/${c.id}/pdf`, `malumotnoma-${c.number}.pdf`),
  revokeCertificate: (id, reason) => api(`/api/admin/certificates/${id}/revoke`, { method: 'POST', body: { reason } }),
  users: (params) => api('/api/admin/users', { params }),
  stats: (from, to) => api('/api/admin/stats', { params: { from, to, ...worldParams() } }),
  blockUser: (id) => api(`/api/admin/users/${id}/block`, { method: 'PATCH' }),
  unblockUser: (id) => api(`/api/admin/users/${id}/unblock`, { method: 'PATCH' }),
  deleteReview: (id) => api(`/api/admin/reviews/${id}`, { method: 'DELETE' }),
  audit: (params) => api('/api/admin/audit', { params: { ...params, ...worldParams() } }),
  auditActions: () => api('/api/admin/audit/actions'),
  system: () => api('/api/admin/system'),
  visits: (days) => api('/api/admin/visits', { params: { days } }),
  runBackup: () => api('/api/admin/system/backups/run', { method: 'POST' }),
  downloadBackup: (name) => downloadFile(`/api/admin/system/backups/download?name=${encodeURIComponent(name)}`, name),
  downloadFilesZip: () => downloadFile('/api/admin/system/files.zip', `baxamed-fayllar-${new Date().toISOString().slice(0, 10)}.zip`),
  archiveAudit: () => api('/api/admin/system/audit/archive', { method: 'POST' }),
  downloadFullBackup: () => {
    const d = new Date()
    const stamp = `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
    return downloadFile('/api/admin/system/backups/full.zip', `baxamed-toliq-nusxa-${stamp}.zip`)
  },
  deletedFiles: () => api('/api/admin/system/deleted-files'),
  restoreFile: (id) => api(`/api/admin/system/deleted-files/${id}/restore`, { method: 'POST' }),
  deletedFile: (f) => downloadFile(`/api/admin/system/deleted-files/${f.id}/file`, f.fileName),
  /** 16.9: email (SMTP) sozlamasi: ko'rish, saqlash, sinov xati, .env ga qaytarish. */
  mailSettings: () => api('/api/admin/system/mail'),
  saveMailSettings: (data) => api('/api/admin/system/mail', { method: 'PUT', body: data }),
  testMailSettings: (settings, to) => api('/api/admin/system/mail/test', { method: 'POST', body: { settings, to: to || null } }),
  resetMailSettings: () => api('/api/admin/system/mail', { method: 'DELETE' }),
  exportAudit: (params) => {
    const q = new URLSearchParams(Object.entries(params).filter(([, v]) => v !== '' && v != null))
    return downloadFile(`/api/admin/audit/export?${q}${worldQuery()}`, `audit-jurnal.xlsx`)
  },
  permissions: (userId) => api(`/api/admin/users/${userId}/permissions`),
  setPermissions: (userId, permissions) =>
    api(`/api/admin/users/${userId}/permissions`, { method: 'PUT', body: { permissions } }),
  resetTwoFactor: (userId) => api(`/api/admin/users/${userId}/2fa/reset`, { method: 'POST' }),
  tempPassword: (userId) => api(`/api/admin/users/${userId}/temp-password`, { method: 'POST' }),
  logoutUserEverywhere: (userId) => api(`/api/admin/users/${userId}/logout-all`, { method: 'POST' }),
  rooms: () => api('/api/admin/rooms'),
  createRoom: (data) => api('/api/admin/rooms', { method: 'POST', body: data }),
  updateRoom: (id, data) => api(`/api/admin/rooms/${id}`, { method: 'PUT', body: data }),
  removeRoom: (id) => api(`/api/admin/rooms/${id}`, { method: 'DELETE' }),
  createLaborant: (data) => api('/api/admin/users/laborants', { method: 'POST', body: data }),
  createCashier: (data) => api('/api/admin/users/cashiers', { method: 'POST', body: data }),
  createWarehouse: (data) => api('/api/admin/users/warehouse', { method: 'POST', body: data }),
  errors: (resolved = false) => api('/api/admin/errors', { params: { resolved } }),
  errorCount: () => api('/api/admin/errors/count'),
  resolveError: (id) => api(`/api/admin/errors/${id}/resolve`, { method: 'POST' }),
  resolveAllErrors: () => api('/api/admin/errors/resolve-all', { method: 'POST' }),
  report: (from, to) => api('/api/admin/reports', { params: { from, to, ...worldParams() } }),
  management: (from, to) => api('/api/admin/reports/management', { params: { from, to, ...worldParams() } }),
  exportManagement: (from, to) =>
    downloadFile(`/api/admin/reports/management/export?from=${from}&to=${to}${worldQuery()}`, `rahbar-hisoboti-${from}_${to}.xlsx`),
  exportReport: (type, from, to) =>
    downloadFile(`/api/admin/reports/export?type=${type}${from ? `&from=${from}` : ''}${to ? `&to=${to}` : ''}${worldQuery()}`,
      `hisobot-${type}.xlsx`),
  payroll: (from, to) => api('/api/admin/payroll', { params: { from, to, ...worldParams() } }),
  setCommission: (doctorId, percent) =>
    api(`/api/admin/payroll/doctors/${doctorId}/commission`, { method: 'PUT', body: { percent } }),
  exportPayroll: (from, to) =>
    downloadFile(`/api/admin/payroll/export?${from ? `from=${from}&` : ''}${to ? `to=${to}` : ''}${worldQuery()}`, 'ish-haqi.xlsx'),
  nps: (from, to) => api('/api/admin/nps', { params: { from, to, ...worldParams() } }),
  serviceRates: () => api('/api/admin/payroll/services'),
  setServiceCommission: (id, percent) =>
    api(`/api/admin/payroll/services/${id}/commission`, { method: 'PUT', body: { percent } }),
  createReceptionist: (data) => api('/api/admin/users/receptionists', { method: 'POST', body: data }),
  services: (doctorId) => api(`/api/admin/doctors/${doctorId}/services`),
  serviceCatalog: () => api('/api/admin/service-catalog'),
  createCatalogService: (data) => api('/api/admin/service-catalog', { method: 'POST', body: data }),
  updateCatalogService: (id, data) => api(`/api/admin/service-catalog/${id}`, { method: 'PUT', body: data }),
  setCatalogDoctors: (id, doctorIds) => api(`/api/admin/service-catalog/${id}/doctors`, { method: 'PUT', body: { doctorIds } }),
  attachCatalogDoctor: (id, doctorId) => api(`/api/admin/service-catalog/${id}/doctors/${doctorId}`, { method: 'POST' }),
  setCatalogActive: (id, active) =>
    api(`/api/admin/service-catalog/${id}/${active ? 'activate' : 'deactivate'}`, { method: 'PATCH' }),
  deleteCatalogService: (id) => api(`/api/admin/service-catalog/${id}`, { method: 'DELETE' }),
  createService: (doctorId, data) => api(`/api/admin/doctors/${doctorId}/services`, { method: 'POST', body: data }),
  updateService: (id, data) => api(`/api/admin/services/${id}`, { method: 'PUT', body: data }),
  setServiceActive: (id, active) =>
    api(`/api/admin/services/${id}/${active ? 'activate' : 'deactivate'}`, { method: 'PATCH' }),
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
