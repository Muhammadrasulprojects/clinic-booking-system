import { useEffect, useRef, useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { authApi } from '../api/endpoints.js'
import { useAuth } from '../auth/AuthContext.jsx'
import Alert from '../components/Alert.jsx'
import { safeInternalPath } from './LoginPage.jsx'
import { t } from '../i18n/index.js'

const COOLDOWN = 60

/**
 * Ro'yxatdan o'tgandan keyin: emailga kelgan 6 xonali kod. To'g'ri bo'lsa, akkaunt faollashadi va bemor
 * darhol tizimga kiradi. Kod 15 daqiqa amal qiladi; "Qayta yuborish" bir daqiqada bir marta.
 */
export default function VerifyEmailPage() {
  const { verifyEmail } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const params = new URLSearchParams(location.search)
  const email = params.get('email') ?? ''
  const resendOnOpen = params.get('resend') === '1'
  const [code, setCode] = useState('')
  const [error, setError] = useState(null)
  const [notice, setNotice] = useState(null)
  const [busy, setBusy] = useState(false)
  const [wait, setWait] = useState(COOLDOWN)
  const asked = useRef(false)
  // 16.10: email xizmati ishlamasa, server kod o'rniga akkauntni darhol faollashtiradi
  const [activated, setActivated] = useState(false)

  // Kirish sahifasidan kelindi (parol to'g'ri, email tasdiqlanmagan): yangi kod so'raymiz va natijani aytamiz
  useEffect(() => {
    if (!resendOnOpen || !email || asked.current) return
    asked.current = true
    authApi.resendVerification(email)
      .then((res) => (res?.activated
        ? setActivated(true)
        : setNotice(t("Emailingiz hali tasdiqlanmagan. {0} manziliga yangi kod yubordik.", { 0: email }))))
      .catch((err) => {
        // 429: kod bir daqiqa ichida yuborilgan, eski kod hali ishlaydi
        if (err.status === 429) setNotice(t("Emailingiz hali tasdiqlanmagan. Kod yaqinda yuborilgan: pochtangizni tekshiring."))
        else setError(err.message)
      })
  }, [resendOnOpen, email])

  useEffect(() => {
    if (wait <= 0) return undefined
    const timer = setTimeout(() => setWait((w) => w - 1), 1000)
    return () => clearTimeout(timer)
  }, [wait])

  const digits = code.replace(/\D/g, '').slice(0, 6)

  const submit = async (e) => {
    e?.preventDefault()
    if (digits.length !== 6) return
    setBusy(true)
    setError(null)
    try {
      await verifyEmail(email, digits)
      const from = location.state?.from?.pathname
      navigate(safeInternalPath(from) ? from : '/doctors', { replace: true })
    } catch (err) {
      setError(err.message)
      setCode('')
      setBusy(false)
    }
  }

  const resend = async () => {
    setError(null)
    setNotice(null)
    try {
      const res = await authApi.resendVerification(email)
      if (res?.activated) return setActivated(true)
      setNotice(t("Yangi kod yuborildi. Eski kod endi ishlamaydi."))
      setWait(COOLDOWN)
    } catch (err) {
      setError(err.message)
    }
  }

  if (!email) {
    return (
      <div className="container page auth-page">
        <div className="auth-card">
          <h1>{t("Emailni tasdiqlash")}</h1>
          <p className="muted">{t("Avval ro'yxatdan o'ting yoki tizimga kiring.")}</p>
          <Link to="/register" className="btn btn-primary btn-block">{t("Ro'yxatdan o'tish")}</Link>
        </div>
      </div>
    )
  }

  if (activated) {
    return (
      <div className="container page auth-page">
        <div className="auth-card">
          <h1>{t("Akkaunt faollashtirildi")}</h1>
          <Alert tone="success">{t("Email xizmati hozir kod yubora olmadi, shuning uchun akkauntingiz kodsiz faollashtirildi. Endi kirishingiz mumkin.")}</Alert>
          <Link className="btn btn-primary btn-block" to="/login" state={location.state}>{t('Kirish')}</Link>
        </div>
      </div>
    )
  }

  return (
    <div className="container page auth-page">
      <form className="auth-card" onSubmit={submit} noValidate>
        <h1>{t("Emailni tasdiqlash")}</h1>
        <p className="muted">
          {t("{0} manziliga 6 xonali kod yubordik. Uni shu yerga kiriting: shundan keyin akkauntingiz ishlaydi.", { 0: email })}
        </p>
        <Alert tone="success" onClose={() => setNotice(null)}>{notice}</Alert>
        <Alert>{error}</Alert>
        <div className="field">
          <label htmlFor="verify-code">{t("Kod")}</label>
          <input id="verify-code" className="code-input" inputMode="numeric" autoComplete="one-time-code" autoFocus
            maxLength={7} placeholder="••••••" value={code}
            onChange={(e) => {
              setCode(e.target.value)
              if (e.target.value.replace(/\D/g, '').length === 6) setTimeout(() => e.target.form?.requestSubmit(), 0)
            }} />
        </div>
        <button type="submit" className="btn btn-primary btn-block" disabled={busy || digits.length !== 6}>
          {busy ? t('Tekshirilmoqda') : t('Tasdiqlash')}
        </button>
        <button type="button" className="btn btn-ghost btn-block" disabled={wait > 0} onClick={resend}>
          {wait > 0 ? t("Kodni qayta yuborish ({0} s)", { 0: wait }) : t("Kodni qayta yuborish")}
        </button>
        <p className="muted small">
          {t("Xat kelmadimi? \"Spam\" papkasini tekshiring. Email noto'g'ri yozilgan bo'lsa,")}{' '}
          <Link to="/register">{t("qaytadan ro'yxatdan o'ting")}</Link>.
        </p>
      </form>
    </div>
  )
}
