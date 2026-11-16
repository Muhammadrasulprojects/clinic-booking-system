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
import ReceptionPage from './pages/reception/ReceptionPage.jsx'
import QueueBoardPage from './pages/QueueBoardPage.jsx'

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

        {/* Shifokor */}
        <Route path="doctor" element={<RequireRole roles={['DOCTOR']}><DoctorAppointmentsPage /></RequireRole>} />
        <Route path="doctor/schedule" element={<RequireRole roles={['DOCTOR']}><SchedulePage /></RequireRole>} />

        {/* Registrator (admin ham kira oladi) */}
        <Route path="reception" element={<RequireRole roles={['RECEPTIONIST', 'ADMIN']}><ReceptionPage /></RequireRole>} />

        {/* Admin */}
        <Route path="admin" element={<Navigate to="/admin/stats" replace />} />
        <Route path="admin/stats" element={<RequireRole roles={['ADMIN']}><AdminStatsPage /></RequireRole>} />
        <Route path="admin/appointments" element={<RequireRole roles={['ADMIN']}><AdminAppointmentsPage /></RequireRole>} />
        <Route path="admin/doctors" element={<RequireRole roles={['ADMIN']}><AdminDoctorsPage /></RequireRole>} />
        <Route path="admin/users" element={<RequireRole roles={['ADMIN']}><AdminUsersPage /></RequireRole>} />
        <Route path="admin/specialties" element={<RequireRole roles={['ADMIN']}><AdminSpecialtiesPage /></RequireRole>} />

        <Route path="*" element={<NotFoundPage />} />
      </Route>
    </Routes>
  )
}
