import { lazy, Suspense } from 'react'
import { Navigate, Route, Routes } from 'react-router-dom'
import Loading from './components/Loading.jsx'
import Layout from './components/Layout.jsx'
import RequireRole from './auth/RequireRole.jsx'
import HomePage from './pages/HomePage.jsx'
import DoctorsPage from './pages/DoctorsPage.jsx'
import DoctorProfilePage from './pages/DoctorProfilePage.jsx'
import LoginPage from './pages/LoginPage.jsx'
import NotFoundPage from './pages/NotFoundPage.jsx'



// Sahifalar kerak bo'lganda alohida fayl sifatida yuklanadi (code-splitting): birinchi ochilishda faqat
// bosh sahifa, shifokorlar ro'yxati va kirish sahifasi keladi. Telefonda sayt ancha tez ochiladi.
const RegisterPage = lazy(() => import('./pages/RegisterPage.jsx'))
const ForgotPasswordPage = lazy(() => import('./pages/ForgotPasswordPage.jsx'))
const VerifyEmailPage = lazy(() => import('./pages/VerifyEmailPage.jsx'))
const ResetPasswordPage = lazy(() => import('./pages/ResetPasswordPage.jsx'))
const ProfilePage = lazy(() => import('./pages/ProfilePage.jsx'))
const MyAppointmentsPage = lazy(() => import('./pages/patient/MyAppointmentsPage.jsx'))
const DoctorAppointmentsPage = lazy(() => import('./pages/doctor/DoctorAppointmentsPage.jsx'))
const SchedulePage = lazy(() => import('./pages/doctor/SchedulePage.jsx'))
const AdminAppointmentsPage = lazy(() => import('./pages/admin/AdminAppointmentsPage.jsx'))
const AdminDoctorsPage = lazy(() => import('./pages/admin/AdminDoctorsPage.jsx'))
const AdminSpecialtiesPage = lazy(() => import('./pages/admin/AdminSpecialtiesPage.jsx'))
const AdminUsersPage = lazy(() => import('./pages/admin/AdminUsersPage.jsx'))
const AdminStatsPage = lazy(() => import('./pages/admin/AdminStatsPage.jsx'))
const AdminAuditPage = lazy(() => import('./pages/admin/AdminAuditPage.jsx'))
const AdminSystemPage = lazy(() => import('./pages/admin/AdminSystemPage.jsx'))
const AdminServicesPage = lazy(() => import('./pages/admin/AdminServicesPage.jsx'))
const AdminCertificatesPage = lazy(() => import('./pages/admin/AdminCertificatesPage.jsx'))
const MyRecordsPage = lazy(() => import('./pages/patient/MyRecordsPage.jsx'))
const ReceptionPage = lazy(() => import('./pages/reception/ReceptionPage.jsx'))
const QueueBoardPage = lazy(() => import('./pages/QueueBoardPage.jsx'))
const EarningsPage = lazy(() => import('./pages/doctor/EarningsPage.jsx'))
const CashPage = lazy(() => import('./pages/reception/CashPage.jsx'))
const LabPage = lazy(() => import('./pages/lab/LabPage.jsx'))
const AdminHomePage = lazy(() => import('./pages/admin/AdminHomePage.jsx'))
const PatientsPage = lazy(() => import('./pages/patients/PatientsPage.jsx'))
const PatientCardPage = lazy(() => import('./pages/patients/PatientCardPage.jsx'))
const AdminReportsPage = lazy(() => import('./pages/admin/AdminReportsPage.jsx'))
const AdminPayrollPage = lazy(() => import('./pages/admin/AdminPayrollPage.jsx'))
const AdminShiftsPage = lazy(() => import('./pages/admin/AdminShiftsPage.jsx'))
const AdminNpsPage = lazy(() => import('./pages/admin/AdminNpsPage.jsx'))
const StockPage = lazy(() => import('./pages/stock/StockPage.jsx'))
const TemplatesPage = lazy(() => import('./pages/doctor/TemplatesPage.jsx'))
const MyMedicationsPage = lazy(() => import('./pages/patient/MyMedicationsPage.jsx'))
const MyCertificatesPage = lazy(() => import('./pages/patient/MyCertificatesPage.jsx'))
const MyPaymentsPage = lazy(() => import('./pages/patient/MyPaymentsPage.jsx'))
const MyResultsPage = lazy(() => import('./pages/patient/MyResultsPage.jsx'))
const MyHealthPage = lazy(() => import('./pages/patient/MyHealthPage.jsx'))
const VerifyPage = lazy(() => import('./pages/VerifyPage.jsx'))
const AdminRequestsPage = lazy(() => import('./pages/admin/AdminRequestsPage.jsx'))
const AdminMarketingPage = lazy(() => import('./pages/admin/AdminMarketingPage.jsx'))
const CrmPage = lazy(() => import('./pages/reception/CrmPage.jsx'))
const AdminManagementPage = lazy(() => import('./pages/admin/AdminManagementPage.jsx'))

const STAFF = ['DOCTOR', 'RECEPTIONIST', 'LABORANT', 'ADMIN']

export default function App() {
  return (
    <Suspense fallback={<Loading />}>
    <Routes>
      {/* Kutish zalidagi ekran: menyusiz, to'liq ekranda, kirishsiz */}
      <Route path="queue" element={<QueueBoardPage />} />

      <Route element={<Layout />}>
        {/* Hamma uchun ochiq */}
        <Route index element={<HomePage />} />
        <Route path="doctors" element={<DoctorsPage />} />
        <Route path="doctors/:id" element={<DoctorProfilePage />} />
        <Route path="login" element={<LoginPage />} />
        <Route path="verify/:token" element={<VerifyPage />} />
        <Route path="register" element={<RegisterPage />} />
        <Route path="forgot-password" element={<ForgotPasswordPage />} />
        <Route path="verify-email" element={<VerifyEmailPage />} />
        <Route path="reset-password/:token" element={<ResetPasswordPage />} />

        {/* Har qanday kirgan foydalanuvchi */}
        <Route path="profile" element={<RequireRole><ProfilePage /></RequireRole>} />

        {/* Bemor */}
        <Route path="my/appointments" element={<RequireRole roles={['PATIENT']}><MyAppointmentsPage /></RequireRole>} />

        <Route path="my/health" element={<RequireRole roles={['PATIENT']}><MyHealthPage /></RequireRole>} />
        <Route path="my/records" element={<RequireRole roles={['PATIENT']}><MyRecordsPage /></RequireRole>} />
        <Route path="my/results" element={<RequireRole roles={['PATIENT']}><MyResultsPage /></RequireRole>} />
        <Route path="my/medications" element={<RequireRole roles={['PATIENT']}><MyMedicationsPage /></RequireRole>} />
        <Route path="my/certificates" element={<RequireRole roles={['PATIENT']}><MyCertificatesPage /></RequireRole>} />
        <Route path="my/payments" element={<RequireRole roles={['PATIENT']}><MyPaymentsPage /></RequireRole>} />

        {/* Shifokor */}
        <Route path="doctor" element={<RequireRole roles={['DOCTOR']}><DoctorAppointmentsPage /></RequireRole>} />
        <Route path="doctor/schedule" element={<RequireRole roles={['DOCTOR']}><SchedulePage /></RequireRole>} />
        <Route path="doctor/templates" element={<RequireRole roles={['DOCTOR']}><TemplatesPage /></RequireRole>} />
        <Route path="doctor/earnings" element={<RequireRole roles={['DOCTOR']}><EarningsPage /></RequireRole>} />

        {/* Registrator (admin ham kira oladi) */}
        <Route path="reception" element={<RequireRole roles={['RECEPTIONIST', 'CASHIER', 'ADMIN']}><ReceptionPage /></RequireRole>} />
        <Route path="reception/cash" element={<RequireRole roles={['RECEPTIONIST', 'CASHIER', 'ADMIN']} need="CASH"><CashPage /></RequireRole>} />

        <Route path="reception/crm" element={<RequireRole roles={['RECEPTIONIST', 'ADMIN']} need="CRM"><CrmPage /></RequireRole>} />
        <Route path="reception/stock" element={<RequireRole roles={['RECEPTIONIST', 'WAREHOUSE', 'ADMIN']} need="STOCK"><StockPage /></RequireRole>} />

        {/* Laborant */}
        <Route path="lab" element={<RequireRole roles={['LABORANT', 'ADMIN']}><LabPage /></RequireRole>} />

        {/* Bemor kartasi: barcha xodimlar */}
        <Route path="patients" element={<RequireRole roles={STAFF}><PatientsPage /></RequireRole>} />
        <Route path="patients/:id" element={<RequireRole roles={STAFF}><PatientCardPage /></RequireRole>} />

        {/* Admin */}
        <Route path="admin" element={<RequireRole roles={['ADMIN']}><AdminHomePage /></RequireRole>} />
        {/* Hisobotlar: admin yoki admin "REPORTS" ruxsatini bergan xodim */}
        <Route path="admin/management" element={<RequireRole roles={['ADMIN']} perm="REPORTS"><AdminManagementPage /></RequireRole>} />
        <Route path="admin/stats" element={<RequireRole roles={['ADMIN']} perm="REPORTS"><AdminStatsPage /></RequireRole>} />
        <Route path="admin/appointments" element={<RequireRole roles={['ADMIN']}><AdminAppointmentsPage /></RequireRole>} />
        <Route path="admin/doctors" element={<RequireRole roles={['ADMIN']}><AdminDoctorsPage /></RequireRole>} />
        <Route path="admin/users" element={<RequireRole roles={['ADMIN']}><AdminUsersPage /></RequireRole>} />
        <Route path="admin/finance" element={<Navigate to="/admin/finance/reports" replace />} />
        <Route path="admin/finance/reports" element={<RequireRole roles={['ADMIN']} perm="REPORTS"><AdminReportsPage /></RequireRole>} />
        <Route path="admin/finance/payroll" element={<RequireRole roles={['ADMIN']}><AdminPayrollPage /></RequireRole>} />
        <Route path="admin/finance/shifts" element={<RequireRole roles={['ADMIN']}><AdminShiftsPage /></RequireRole>} />
        <Route path="admin/finance/nps" element={<RequireRole roles={['ADMIN']}><AdminNpsPage /></RequireRole>} />
        <Route path="admin/stock" element={<RequireRole roles={['ADMIN']}><StockPage /></RequireRole>} />
        <Route path="admin/requests" element={<RequireRole roles={['ADMIN']}><AdminRequestsPage /></RequireRole>} />
        <Route path="admin/marketing" element={<RequireRole roles={['ADMIN']}><AdminMarketingPage /></RequireRole>} />
        <Route path="admin/certificates" element={<RequireRole roles={['ADMIN']}><AdminCertificatesPage /></RequireRole>} />
        <Route path="admin/audit" element={<RequireRole roles={['ADMIN']}><AdminAuditPage /></RequireRole>} />
        <Route path="admin/system" element={<RequireRole roles={['ADMIN']}><AdminSystemPage /></RequireRole>} />
        <Route path="admin/services" element={<RequireRole roles={['ADMIN']}><AdminServicesPage /></RequireRole>} />
        <Route path="admin/specialties" element={<RequireRole roles={['ADMIN']}><AdminSpecialtiesPage /></RequireRole>} />

        <Route path="*" element={<NotFoundPage />} />
      </Route>
    </Routes>
    </Suspense>
  )
}
