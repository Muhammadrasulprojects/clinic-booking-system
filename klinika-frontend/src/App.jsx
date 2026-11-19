import { Navigate, Route, Routes } from 'react-router-dom'
import Layout from './components/Layout.jsx'
import RequireRole from './auth/RequireRole.jsx'
import HomePage from './pages/HomePage.jsx'
import DoctorsPage from './pages/DoctorsPage.jsx'
import DoctorProfilePage from './pages/DoctorProfilePage.jsx'
import LoginPage from './pages/LoginPage.jsx'
import RegisterPage from './pages/RegisterPage.jsx'
import ProfilePage from './pages/ProfilePage.jsx'
import NotFoundPage from './pages/NotFoundPage.jsx'
import MyAppointmentsPage from './pages/patient/MyAppointmentsPage.jsx'
import DoctorAppointmentsPage from './pages/doctor/DoctorAppointmentsPage.jsx'
import SchedulePage from './pages/doctor/SchedulePage.jsx'
import AdminAppointmentsPage from './pages/admin/AdminAppointmentsPage.jsx'
import AdminDoctorsPage from './pages/admin/AdminDoctorsPage.jsx'
import AdminSpecialtiesPage from './pages/admin/AdminSpecialtiesPage.jsx'
import AdminUsersPage from './pages/admin/AdminUsersPage.jsx'
import AdminStatsPage from './pages/admin/AdminStatsPage.jsx'
import AdminAuditPage from './pages/admin/AdminAuditPage.jsx'
import MyRecordsPage from './pages/patient/MyRecordsPage.jsx'
import ReceptionPage from './pages/reception/ReceptionPage.jsx'
import QueueBoardPage from './pages/QueueBoardPage.jsx'

import EarningsPage from './pages/doctor/EarningsPage.jsx'
import CashPage from './pages/reception/CashPage.jsx'
import LabPage from './pages/lab/LabPage.jsx'
import AdminReportsPage from './pages/admin/AdminReportsPage.jsx'
import AdminPayrollPage from './pages/admin/AdminPayrollPage.jsx'
import AdminShiftsPage from './pages/admin/AdminShiftsPage.jsx'
import AdminNpsPage from './pages/admin/AdminNpsPage.jsx'
import StockPage from './pages/stock/StockPage.jsx'
import TemplatesPage from './pages/doctor/TemplatesPage.jsx'
import MyMedicationsPage from './pages/patient/MyMedicationsPage.jsx'
import MyResultsPage from './pages/patient/MyResultsPage.jsx'

export default function App() {
  return (
    <Routes>
      {/* Kutish zalidagi ekran: menyusiz, to'liq ekranda, kirishsiz */}
      <Route path="queue" element={<QueueBoardPage />} />

      <Route element={<Layout />}>
        {/* Hamma uchun ochiq */}
        <Route index element={<HomePage />} />
        <Route path="doctors" element={<DoctorsPage />} />
        <Route path="doctors/:id" element={<DoctorProfilePage />} />
        <Route path="login" element={<LoginPage />} />
        <Route path="register" element={<RegisterPage />} />

        {/* Har qanday kirgan foydalanuvchi */}
        <Route path="profile" element={<RequireRole><ProfilePage /></RequireRole>} />

        {/* Bemor */}
        <Route path="my/appointments" element={<RequireRole roles={['PATIENT']}><MyAppointmentsPage /></RequireRole>} />

        <Route path="my/records" element={<RequireRole roles={['PATIENT']}><MyRecordsPage /></RequireRole>} />
        <Route path="my/results" element={<RequireRole roles={['PATIENT']}><MyResultsPage /></RequireRole>} />
        <Route path="my/medications" element={<RequireRole roles={['PATIENT']}><MyMedicationsPage /></RequireRole>} />

        {/* Shifokor */}
        <Route path="doctor" element={<RequireRole roles={['DOCTOR']}><DoctorAppointmentsPage /></RequireRole>} />
        <Route path="doctor/schedule" element={<RequireRole roles={['DOCTOR']}><SchedulePage /></RequireRole>} />
        <Route path="doctor/templates" element={<RequireRole roles={['DOCTOR']}><TemplatesPage /></RequireRole>} />
        <Route path="doctor/earnings" element={<RequireRole roles={['DOCTOR']}><EarningsPage /></RequireRole>} />

        {/* Registrator (admin ham kira oladi) */}
        <Route path="reception" element={<RequireRole roles={['RECEPTIONIST', 'ADMIN']}><ReceptionPage /></RequireRole>} />
        <Route path="reception/cash" element={<RequireRole roles={['RECEPTIONIST', 'ADMIN']}><CashPage /></RequireRole>} />

        <Route path="reception/stock" element={<RequireRole roles={['RECEPTIONIST', 'ADMIN']}><StockPage /></RequireRole>} />

        {/* Laborant */}
        <Route path="lab" element={<RequireRole roles={['LABORANT']}><LabPage /></RequireRole>} />

        {/* Admin */}
        <Route path="admin" element={<Navigate to="/admin/stats" replace />} />
        <Route path="admin/stats" element={<RequireRole roles={['ADMIN']}><AdminStatsPage /></RequireRole>} />
        <Route path="admin/appointments" element={<RequireRole roles={['ADMIN']}><AdminAppointmentsPage /></RequireRole>} />
        <Route path="admin/doctors" element={<RequireRole roles={['ADMIN']}><AdminDoctorsPage /></RequireRole>} />
        <Route path="admin/users" element={<RequireRole roles={['ADMIN']}><AdminUsersPage /></RequireRole>} />
        <Route path="admin/finance" element={<Navigate to="/admin/finance/reports" replace />} />
        <Route path="admin/finance/reports" element={<RequireRole roles={['ADMIN']}><AdminReportsPage /></RequireRole>} />
        <Route path="admin/finance/payroll" element={<RequireRole roles={['ADMIN']}><AdminPayrollPage /></RequireRole>} />
        <Route path="admin/finance/shifts" element={<RequireRole roles={['ADMIN']}><AdminShiftsPage /></RequireRole>} />
        <Route path="admin/finance/nps" element={<RequireRole roles={['ADMIN']}><AdminNpsPage /></RequireRole>} />
        <Route path="admin/stock" element={<RequireRole roles={['ADMIN']}><StockPage /></RequireRole>} />
        <Route path="admin/audit" element={<RequireRole roles={['ADMIN']}><AdminAuditPage /></RequireRole>} />
        <Route path="admin/specialties" element={<RequireRole roles={['ADMIN']}><AdminSpecialtiesPage /></RequireRole>} />

        <Route path="*" element={<NotFoundPage />} />
      </Route>
    </Routes>
  )
}
