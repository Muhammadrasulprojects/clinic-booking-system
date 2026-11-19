import { t } from '../i18n/index.js'
import { useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext.jsx'
import Field from '../components/Field.jsx'
import Alert from '../components/Alert.jsx'
import { homeFor } from '../utils/format.js'

export default function LoginPage() {
  const { login } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const [form, setForm] = useState({ email: '', password: '' })
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)

  const onChange = (e) => setForm({ ...form, [e.target.name]: e.target.value })

  const onSubmit = async (e) => {
    e.preventDefault()
    setBusy(true)
    setError(null)
    try {
      const user = await login(form.email, form.password)
      // Shifokor profilidan "kirish"ga yuborilgan bo'lsa, o'sha sahifaga qaytaramiz
      const from = location.state?.from?.pathname
      navigate(from && from !== '/login' ? from : homeFor(user.role), { replace: true })
    } catch (err) {
      setError(err.message)
      setBusy(false)
    }
  }

  return (
    <div className="container page auth-page">
      <form className="auth-card" onSubmit={onSubmit} noValidate>
        <h1>{t('Kirish')}</h1>
        <Alert>{error}</Alert>
        <Field label="Email" name="email" type="email" autoComplete="email" value={form.email} onChange={onChange} required />
        <Field
          label={t('Parol')}
          name="password"
          type="password"
          autoComplete="current-password"
          value={form.password}
          onChange={onChange}
          required
        />
        <button type="submit" className="btn btn-primary btn-block" disabled={busy}>
          {busy ? t('Kirilmoqda') : t('Kirish')}
        </button>
        <p className="muted small">
          {t("Akkauntingiz yo'qmi?")} <Link to="/register" state={location.state}>{t("Ro'yxatdan o'ting")}</Link>
        </p>

        <details className="demo-accounts">
          <summary>{t('Sinov uchun akkauntlar')}</summary>
          <p>
            Admin: admin@klinika.uz, {t('parol')} Admin12345
            <br />
            {t('Shifokor')}: aziz.karimov@klinika.uz, {t('parol')} Doctor12345
            <br />
            {t('Registrator')}: registrator@klinika.uz, {t('parol')} Reception12345
          </p>
        </details>
      </form>
    </div>
  )
}
