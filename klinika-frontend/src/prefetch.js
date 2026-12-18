/**
 * 16.12: sahifalar oldindan yuklanadi — kirgandan keyin, brauzer bo'sh paytida shu rolga kerakli sahifalar
 * kodini fonda oladi. Keyin menyudan o'tish darhol bo'ladi ("yuklanmoqda" belgisisiz). Sekin internetda
 * (Save-Data yoki 2G) hech narsa oldindan yuklanmaydi.
 */
const BY_ROLE = {
  ADMIN: [
    () => import('./pages/admin/AdminHomePage.jsx'),
    () => import('./pages/reception/ReceptionPage.jsx'),
    () => import('./pages/patients/PatientsPage.jsx'),
    () => import('./pages/patients/PatientCardPage.jsx'),
    () => import('./pages/admin/AdminManagementPage.jsx'),
    () => import('./pages/admin/AdminStatsPage.jsx'),
    () => import('./pages/admin/AdminSystemPage.jsx'),
    () => import('./pages/admin/AdminAuditPage.jsx'),
    () => import('./pages/admin/AdminUsersPage.jsx'),
  ],
  RECEPTIONIST: [
    () => import('./pages/reception/ReceptionPage.jsx'),
    () => import('./pages/patients/PatientsPage.jsx'),
    () => import('./pages/patients/PatientCardPage.jsx'),
    () => import('./pages/reception/CashPage.jsx'),
    () => import('./pages/reception/CrmPage.jsx'),
  ],
  CASHIER: [() => import('./pages/reception/CashPage.jsx'), () => import('./pages/reception/ReceptionPage.jsx')],
  WAREHOUSE: [() => import('./pages/stock/StockPage.jsx')],
  LABORANT: [() => import('./pages/lab/LabPage.jsx'), () => import('./pages/patients/PatientCardPage.jsx')],
  DOCTOR: [
    () => import('./pages/doctor/DoctorAppointmentsPage.jsx'),
    () => import('./pages/patients/PatientCardPage.jsx'),
    () => import('./pages/doctor/SchedulePage.jsx'),
  ],
  PATIENT: [
    () => import('./pages/patient/MyAppointmentsPage.jsx'),
    () => import('./pages/patient/MyHealthPage.jsx'),
    () => import('./pages/patient/MyResultsPage.jsx'),
    () => import('./pages/patient/MyMedicationsPage.jsx'),
  ],
}

const done = new Set()

export function prefetchFor(role) {
  if (!role || done.has(role)) return
  const conn = navigator.connection
  if (conn?.saveData || /2g/.test(conn?.effectiveType ?? '')) return
  done.add(role)
  const list = BY_ROLE[role] ?? []
  let i = 0
  const next = () => {
    if (i >= list.length) return
    list[i++]().catch(() => {}).finally(() => schedule(next))
  }
  schedule(next)
}

function schedule(fn) {
  if (window.requestIdleCallback) window.requestIdleCallback(fn, { timeout: 3000 })
  else setTimeout(fn, 400)
}
