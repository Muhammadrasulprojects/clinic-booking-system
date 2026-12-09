import { t } from '../i18n/index.js'
import { useEffect, useState } from 'react'
import { authApi } from '../api/endpoints.js'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext.jsx'
import Field from '../components/Field.jsx'
import PasswordHint from '../components/PasswordHint.jsx'
import Alert from '../components/Alert.jsx'
import { safeInternalPath } from './LoginPage.jsx'

export default function RegisterPage() {
  const { register } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const [form, setForm] = useState({ fullName: '', email: '', phone: '', password: '', referralCode: new URLSearchParams(location.search).get('ref') ?? '' })
  const [error, setError] = useState(null)
  const [fieldErrors, setFieldErrors] = useState({})
  const [busy, setBusy] = useState(false)
  // Email xizmati sozlanmagan bo'lsa, onlayn ro'yxatdan o'tish yopiq (kodni yuborib bo'lmaydi)
  const [open, setOpen] = useState(true)
  useEffect(() => {
    let live = true
    authApi.recovery().then((o) => live && setOpen(o.registration !== false)).catch(() => {})
    return () => {
      live = false
    }
  }, [])

  const onChange = (e) => setForm({ ...form, [e.target.name]: e.target.value })

  const onSubmit = async (e) => {
    e.preventDefault()
    setBusy(true)
    setError(null)
    setFieldErrors({})
    try {
      const res = await register({ ...form, phone: form.phone || null, referralCode: form.referralCode.trim() || null })
      if (res.verifyEmail) {
        navigate(`/verify-email?email=${encodeURIComponent(res.verifyEmail)}`, { state: location.state, replace: true })
        return
      }
      const from = location.state?.from?.pathname
      navigate(safeInternalPath(from) ? from : '/doctors', { replace: true })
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
        {!open && (
          <Alert tone="info">
            {t("Onlayn ro'yxatdan o'tish vaqtincha yopiq. Klinikaga qo'ng'iroq qiling: registratura sizni yozib qo'yadi.")}{' '}
            <a href="tel:+998712000000">+998 71 200 00 00</a>
          </Alert>
        )}
        <p className="muted">{t("Qabulga yozilish uchun akkaunt kerak. Emailingizga tasdiqlash kodi keladi: haqiqiy manzilni yozing.")}</p>
        <Alert>{error}</Alert>
        <Field label={t('Ism va familiya')} name="fullName" autoComplete="name" value={form.fullName} onChange={onChange} error={fieldErrors.fullName} />
        <Field label={t("Email")} name="email" type="email" autoComplete="email" value={form.email} onChange={onChange} error={fieldErrors.email} />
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
          value={form.password}
          onChange={onChange}
          error={fieldErrors.password}
        />
        <PasswordHint password={form.password} />
        <Field label={t("Do'st taklif kodi (ixtiyoriy)")} name="referralCode" value={form.referralCode} onChange={onChange} error={fieldErrors.referralCode}
          hint={t('Do\'stingiz bergan kod bo\'lsa, kiriting: ikkalangizga chegirma beriladi')} maxLength={20} />
        <button type="submit" className="btn btn-primary btn-block" disabled={busy || !open}>
          {busy ? t('Yaratilmoqda') : t('Akkaunt yaratish')}
        </button>
        <p className="muted small">
          {t('Akkauntingiz bormi?')} <Link to="/login" state={location.state}>{t('Kiring')}</Link>
        </p>
      </form>
    </div>
  )
}
