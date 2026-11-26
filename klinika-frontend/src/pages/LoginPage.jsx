import { t } from '../i18n/index.js'
import { useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext.jsx'
import Field from '../components/Field.jsx'
import Alert from '../components/Alert.jsx'
import { homeFor } from '../utils/format.js'

export default function LoginPage() {
  const { login, verifyTwoFactor } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const [form, setForm] = useState({ email: '', password: '', remember: true })
  const [challenge, setChallenge] = useState(null) // ikki bosqichli kirishning 2-bosqichi
  const [code, setCode] = useState('')
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)

  const onChange = (e) => setForm({ ...form, [e.target.name]: e.target.type === 'checkbox' ? e.target.checked : e.target.value })

  const finish = (user) => {
    // Shifokor profilidan "kirish"ga yuborilgan bo'lsa, o'sha sahifaga qaytaramiz
    const from = location.state?.from?.pathname
    navigate(safeInternalPath(from) ? from : homeFor(user.role), { replace: true })
  }

  const onSubmit = async (e) => {
    e.preventDefault()
    setBusy(true)
    setError(null)
    try {
      const result = await login(form.email, form.password, form.remember)
      if (result.twoFactor) {
        setChallenge(result.challenge)
        setBusy(false)
        return
      }
      finish(result)
    } catch (err) {
      setError(err.message)
      setBusy(false)
    }
  }

  const onCode = async (e) => {
    e.preventDefault()
    setBusy(true)
    setError(null)
    try {
      finish(await verifyTwoFactor(challenge, code))
    } catch (err) {
      setError(err.message)
      setBusy(false)
      // 5 daqiqalik bosqich tugagan bo'lsa, parolni qaytadan so'raymiz
      if (err.status === 401 && /qaytadan kiring|log in again|войдите снова/i.test(err.message)) setChallenge(null)
    }
  }

  if (challenge) {
    return (
      <div className="container page auth-page">
        <form className="auth-card" onSubmit={onCode} noValidate>
          <h1>{t('Tasdiqlash kodi')}</h1>
          <p className="muted">{t("Telefoningizdagi autentifikator ilovasini (Google Authenticator va boshqalar) oching va BaxaMed uchun 6 xonali kodni kiriting.")}</p>
          <Alert>{error}</Alert>
          <Field label={t('Kod')} name="code" inputMode="numeric" autoComplete="one-time-code" autoFocus
            value={code} onChange={(e) => setCode(e.target.value)} maxLength={12} required
            hint={t("Telefon yo'qolgan bo'lsa, zaxira kodlardan birini kiriting (masalan, abcd-efgh).")} />
          <button type="submit" className="btn btn-primary btn-block" disabled={busy || code.trim().length < 6}>
            {busy ? t('Tekshirilmoqda') : t('Tasdiqlash')}
          </button>
          <button type="button" className="btn btn-ghost btn-block" onClick={() => { setChallenge(null); setCode(''); setError(null) }}>
            {t('Orqaga')}
          </button>
        </form>
      </div>
    )
  }

  return (
    <div className="container page auth-page">
      <form className="auth-card" onSubmit={onSubmit} noValidate>
        <h1>{t('Kirish')}</h1>
        <Alert>{error}</Alert>
        <Field label={t("Email")} name="email" type="email" autoComplete="email" value={form.email} onChange={onChange} required />
        <Field
          label={t('Parol')}
          name="password"
          type="password"
          autoComplete="current-password"
          value={form.password}
          onChange={onChange}
          required
        />
        <div className="auth-row">
          <label className="checkbox">
            <input type="checkbox" name="remember" checked={form.remember} onChange={onChange} />
            {t('Meni eslab qol')}
          </label>
          <Link to="/forgot-password" className="small">{t('Parolni unutdingizmi?')}</Link>
        </div>
        <button type="submit" className="btn btn-primary btn-block" disabled={busy}>
          {busy ? t('Kirilmoqda') : t('Kirish')}
        </button>
        <p className="muted small">
          {t("Akkauntingiz yo'qmi?")} <Link to="/register" state={location.state}>{t("Ro'yxatdan o'ting")}</Link>
        </p>

        <details className="demo-accounts">
          <summary>{t('Sinov uchun akkauntlar')}</summary>
          <p>
            {t("Admin: admin@klinika.uz,")}{' '}{t('parol')}{' '}{t("Admin12345")}
            <br />
            {t('Shifokor')}{t(": aziz.karimov@klinika.uz,")}{' '}{t('parol')}{' '}{t("Doctor12345")}
            <br />
            {t('Registrator')}{t(": registrator@klinika.uz,")}{' '}{t('parol')}{' '}{t("Reception12345")}
          </p>
        </details>
      </form>
    </div>
  )
}

/** Faqat saytning o'z sahifasiga qaytaramiz: "//evil.com" yoki "/\\evil.com" kabi tashqi manzillar rad etiladi. */
export function safeInternalPath(path) {
  return typeof path === 'string' && /^\/(?![/\\])/.test(path) && !path.startsWith('/login')
}
