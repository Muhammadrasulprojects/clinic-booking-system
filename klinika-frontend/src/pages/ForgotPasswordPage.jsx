import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { authApi } from '../api/endpoints.js'
import Field from '../components/Field.jsx'
import Alert from '../components/Alert.jsx'
import Loading from '../components/Loading.jsx'
import { t } from '../i18n/index.js'

const CLINIC_PHONE = '+998 71 200 00 00'

/**
 * "Parolni unutdim". Uch yo'l, oddiydan murakkabga:
 *  1) havola emailga va/yoki Telegram'ga (server qaysi biri yoqilganini aytadi);
 *  2) ular o'chiq bo'lsa yoki xabar kelmasa: klinikaga murojaat — registrator yoki admin vaqtinchalik parol beradi,
 *     birinchi kirishda o'z parolingizni qo'yasiz.
 * Javob akkaunt bor-yo'qligini oshkor qilmaydi.
 */
export default function ForgotPasswordPage() {
  const [options, setOptions] = useState(null)
  const [email, setEmail] = useState('')
  const [sent, setSent] = useState(false)
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    let live = true
    authApi.recovery().then((o) => live && setOptions(o)).catch(() => live && setOptions({ email: false, telegram: false }))
    return () => {
      live = false
    }
  }, [])

  const onSubmit = async (e) => {
    e.preventDefault()
    setBusy(true)
    setError(null)
    try {
      await authApi.forgotPassword(email.trim())
      setSent(true)
    } catch (err) {
      setError(err.message)
    } finally {
      setBusy(false)
    }
  }

  const online = options && (options.email || options.telegram)
  const channels = options?.email && options?.telegram ? t("emailingizga va Telegram'ga")
    : options?.telegram ? t("Telegram'ga (bot ulangan bo'lsa)") : t('emailingizga')

  const contactClinic = (
    <div className="recovery-help">
      <h2 className="h4">{t('Klinika orqali tiklash')}</h2>
      <p className="muted small">
        {t("Registraturaga keling yoki qo'ng'iroq qiling: shaxsingizni tekshirib, vaqtinchalik parol berishadi. U bilan kirganingizda o'zingiz yangi parol qo'yasiz.")}
      </p>
      <a className="btn btn-ghost btn-block" href={`tel:${CLINIC_PHONE.replace(/\s/g, '')}`}>{CLINIC_PHONE}</a>
      <p className="muted small">{t("Klinika xodimi bo'lsangiz, administratorga murojaat qiling.")}</p>
    </div>
  )

  return (
    <div className="container page auth-page">
      <div className="auth-card">
        <h1>{t('Parolni tiklash')}</h1>
        {!options ? <Loading /> : sent ? (
          <>
            <Alert tone="success">
              {t("Agar bunday akkaunt bo'lsa, parolni tiklash havolasi {0} yuborildi. Havola 30 daqiqa amal qiladi.", { 0: channels })}
            </Alert>
            <p className="muted small">{t("Xabar kelmasa, \"Spam\" papkasini tekshiring yoki quyidagi yo'ldan foydalaning.")}</p>
            {contactClinic}
            <Link to="/login" className="btn btn-ghost btn-block">{t('Kirish sahifasiga qaytish')}</Link>
          </>
        ) : online ? (
          <form className="stack" onSubmit={onSubmit} noValidate>
            <p className="muted">{t("Akkauntingiz emailini kiriting: yangi parol o'rnatish uchun havolani {0} yuboramiz.", { 0: channels })}</p>
            <Alert>{error}</Alert>
            <Field label={t('Email')} name="email" type="email" autoComplete="email" value={email}
              onChange={(e) => setEmail(e.target.value)} required />
            <button type="submit" className="btn btn-primary btn-block" disabled={busy || !email.includes('@')}>
              {busy ? t('Yuborilmoqda') : t('Havola yuborish')}
            </button>
            {contactClinic}
            <p className="muted small"><Link to="/login">{t('Kirish sahifasiga qaytish')}</Link></p>
          </form>
        ) : (
          <>
            <p className="muted">{t("Bu saytda parolni email orqali tiklash hozircha yoqilmagan.")}</p>
            {contactClinic}
            <p className="muted small"><Link to="/login">{t('Kirish sahifasiga qaytish')}</Link></p>
          </>
        )}
      </div>
    </div>
  )
}
