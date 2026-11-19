import { t } from '../i18n/index.js'
import { useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext.jsx'
import Field from '../components/Field.jsx'
import Alert from '../components/Alert.jsx'

export default function RegisterPage() {
  const { register } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const [form, setForm] = useState({ fullName: '', email: '', phone: '', password: '' })
  const [error, setError] = useState(null)
  const [fieldErrors, setFieldErrors] = useState({})
  const [busy, setBusy] = useState(false)

  const onChange = (e) => setForm({ ...form, [e.target.name]: e.target.value })

  const onSubmit = async (e) => {
    e.preventDefault()
    setBusy(true)
    setError(null)
    setFieldErrors({})
    try {
      await register({ ...form, phone: form.phone || null })
      navigate(location.state?.from?.pathname ?? '/doctors', { replace: true })
    } catch (err) {
      setError(err.message)
      setFieldErrors(err.fieldErrors ?? {})
      setBusy(false)
    }
  }

  return (
    <div className="container page auth-page">
      <form className="auth-card" onSubmit={onSubmit} noValidate>
        <h1>{t("Ro'yxatdan o'tish")}</h1>
        <p className="muted">{t('Qabulga yozilish uchun akkaunt kerak. Bu bir daqiqa oladi.')}</p>
        <Alert>{error}</Alert>
        <Field label={t('Ism va familiya')} name="fullName" autoComplete="name" value={form.fullName} onChange={onChange} error={fieldErrors.fullName} />
        <Field label="Email" name="email" type="email" autoComplete="email" value={form.email} onChange={onChange} error={fieldErrors.email} />
        <Field
          label={t('Telefon')}
          name="phone"
          type="tel"
          autoComplete="tel"
          placeholder="+998 90 123 45 67"
          value={form.phone}
          onChange={onChange}
          error={fieldErrors.phone}
        />
        <Field
          label={t('Parol')}
          name="password"
          type="password"
          autoComplete="new-password"
          hint={t('Kamida 8 ta belgi')}
          value={form.password}
          onChange={onChange}
          error={fieldErrors.password}
        />
        <button type="submit" className="btn btn-primary btn-block" disabled={busy}>
          {busy ? t('Yaratilmoqda') : t('Akkaunt yaratish')}
        </button>
        <p className="muted small">
          {t('Akkauntingiz bormi?')} <Link to="/login" state={location.state}>{t('Kiring')}</Link>
        </p>
      </form>
    </div>
  )
}
