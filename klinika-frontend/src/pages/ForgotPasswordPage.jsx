import { useState } from 'react'
import { Link } from 'react-router-dom'
import { authApi } from '../api/endpoints.js'
import Field from '../components/Field.jsx'
import Alert from '../components/Alert.jsx'
import { t } from '../i18n/index.js'

/** "Parolni unutdim": emailga 30 daqiqalik havola yuboriladi. Javob akkaunt bor-yo'qligini oshkor qilmaydi. */
export default function ForgotPasswordPage() {
  const [email, setEmail] = useState('')
  const [sent, setSent] = useState(false)
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)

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

  return (
    <div className="container page auth-page">
      <form className="auth-card" onSubmit={onSubmit} noValidate>
        <h1>{t('Parolni tiklash')}</h1>
        {sent ? (
          <>
            <Alert tone="success">
              {t("Agar bu email bilan akkaunt bo'lsa, unga parolni tiklash havolasi yuborildi. Havola 30 daqiqa amal qiladi.")}
            </Alert>
            <p className="muted small">{t("Xat kelmasa, \"Spam\" papkasini tekshiring yoki klinika registraturasiga murojaat qiling.")}</p>
            <Link to="/login" className="btn btn-ghost btn-block">{t('Kirish sahifasiga qaytish')}</Link>
          </>
        ) : (
          <>
            <p className="muted">{t("Akkauntingiz emailini kiriting: yangi parol o'rnatish uchun havola yuboramiz.")}</p>
            <Alert>{error}</Alert>
            <Field label={t('Email')} name="email" type="email" autoComplete="email" value={email}
              onChange={(e) => setEmail(e.target.value)} required />
            <button type="submit" className="btn btn-primary btn-block" disabled={busy || !email.includes('@')}>
              {busy ? t('Yuborilmoqda') : t('Havola yuborish')}
            </button>
            <p className="muted small"><Link to="/login">{t('Kirish sahifasiga qaytish')}</Link></p>
          </>
        )}
      </form>
    </div>
  )
}
