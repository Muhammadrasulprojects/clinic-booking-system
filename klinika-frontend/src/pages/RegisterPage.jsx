import { t } from '../i18n/index.js'
import { useEffect, useState } from 'react'
import { authApi } from '../api/endpoints.js'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext.jsx'
import Field from '../components/Field.jsx'
import PasswordHint from '../components/PasswordHint.jsx'
import PhoneField from '../components/PhoneField.jsx'
import { cleanName, nameError, phoneError } from '../utils/phone.js'
import Alert from '../components/Alert.jsx'
import { safeInternalPath } from './LoginPage.jsx'

export default function RegisterPage() {
  const { register } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const [form, setForm] = useState({ fullName: '', email: '', phone: '', password: '', referralCode: new URLSearchParams(location.search).get('ref') ?? '' })
  const [error, setError] = useState(null)
  const [fieldErrors, setFieldErrors] = useState({})
  const [taken, setTaken] = useState(false) // 409: bu email bilan akkaunt bor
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

  const onChange = (e) => {
    setForm({ ...form, [e.target.name]: e.target.value })
    if (fieldErrors[e.target.name]) setFieldErrors({ ...fieldErrors, [e.target.name]: null })
    if (e.target.name === 'email') setTaken(false)
  }

  const onSubmit = async (e) => {
    e.preventDefault()
    setError(null)
    setTaken(false)
    // 16.13: qat'iy tekshiruv brauzerning o'zida ham — xato maydon ostida darhol ko'rinadi
    const local = { fullName: nameError(form.fullName), phone: phoneError(form.phone) }
    if (!form.email.trim()) local.email = t('Email kiritilmagan')
    if (Object.values(local).some(Boolean)) {
      setFieldErrors(local)
      return
    }
    setBusy(true)
    setFieldErrors({})
    try {
      const res = await register({ ...form, fullName: cleanName(form.fullName), phone: form.phone.trim(), referralCode: form.referralCode.trim() || null })
      if (res.verifyEmail) {
        navigate(`/verify-email?email=${encodeURIComponent(res.verifyEmail)}`, { state: location.state, replace: true })
        return
      }
      const from = location.state?.from?.pathname
      navigate(safeInternalPath(from) ? from : '/doctors', { replace: true })
    } catch (err) {
      const fields = err.fieldErrors ?? {}
      if (err.status === 409) {
        // Akkaunt bor: kirish yoki parolni tiklash yo'li shu yerning o'zida
        setTaken(true)
        setFieldErrors({ email: err.message })
        setError(null)
      } else {
        setFieldErrors(fields)
        // Xato bitta maydonga tegishli bo'lsa, u o'sha maydon ostida ko'rinadi (tepada takrorlanmaydi)
        setError(Object.values(fields).includes(err.message) ? null : err.message)
      }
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
        <Field label={t('Ism va familiya')} name="fullName" autoComplete="name" value={form.fullName} onChange={onChange} error={fieldErrors.fullName}
          required hint={t('Pasportdagidek: ism va familiya')} />
        <Field label={t("Email")} name="email" type="email" autoComplete="email" value={form.email} onChange={onChange} error={fieldErrors.email} />
        {taken && (
          <p className="small register-taken">
            <Link to="/login" state={location.state}>{t('Shu email bilan kirish')}</Link>
            {' · '}
            <Link to="/forgot-password">{t('Parolni unutdingizmi?')}</Link>
          </p>
        )}
        <PhoneField value={form.phone} onChange={onChange} error={fieldErrors.phone} required
          hint={t("Majburiy: shu raqamga klinika qo'ng'iroq qiladi. Bitta raqam — bitta bemor akkaunti")} />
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
          hint={t("Do'stingiz bergan kod bo'lsa, kiriting: birinchi qabulingiz to'langach, ikkalangizga chegirma kuponi beriladi")} maxLength={12} />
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
