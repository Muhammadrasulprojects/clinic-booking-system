import { useEffect, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { authApi } from '../api/endpoints.js'
import Field from '../components/Field.jsx'
import Alert from '../components/Alert.jsx'
import PasswordHint from '../components/PasswordHint.jsx'
import { t } from '../i18n/index.js'

/** Emaildagi havola: /reset-password/:token. Yangi parol o'rnatilgach, barcha qurilmalardan chiqiladi. */
export default function ResetPasswordPage() {
  const { token } = useParams()
  const [password, setPassword] = useState('')
  const [repeat, setRepeat] = useState('')
  const [done, setDone] = useState(false)
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  const mismatch = repeat.length > 0 && repeat !== password
  // Havola eskirgan yoki ishlatilgan bo'lsa, parol yozdirib o'tirmasdan darhol aytamiz
  const [valid, setValid] = useState(null)
  useEffect(() => {
    let live = true
    authApi.resetValid(token).then((r) => live && setValid(r.valid)).catch(() => live && setValid(true))
    return () => {
      live = false
    }
  }, [token])

  const onSubmit = async (e) => {
    e.preventDefault()
    if (mismatch) return
    setBusy(true)
    setError(null)
    try {
      await authApi.resetPassword(token, password)
      setDone(true)
    } catch (err) {
      setError(err.message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="container page auth-page">
      <form className="auth-card" onSubmit={onSubmit} noValidate>
        <h1>{t('Yangi parol')}</h1>
        {valid === false && !done ? (
          <>
            <Alert>{t("Havola eskirgan yoki allaqachon ishlatilgan. Yangisini so'rang")}</Alert>
            <Link to="/forgot-password" className="btn btn-primary btn-block">{t("Yangi havola so'rash")}</Link>
          </>
        ) : done ? (
          <>
            <Alert tone="success">{t("Parol o'zgartirildi. Xavfsizlik uchun barcha qurilmalardan chiqildi: yangi parol bilan kiring.")}</Alert>
            <Link to="/login" className="btn btn-primary btn-block">{t('Kirish')}</Link>
          </>
        ) : (
          <>
            <Alert>{error}</Alert>
            {error && <p className="small"><Link to="/forgot-password">{t("Yangi havola so'rash")}</Link></p>}
            <Field label={t('Yangi parol')} name="password" type="password" autoComplete="new-password" value={password}
              onChange={(e) => setPassword(e.target.value)} required />
            <PasswordHint password={password} />
            <Field label={t('Parolni takrorlang')} name="repeat" type="password" autoComplete="new-password" value={repeat}
              onChange={(e) => setRepeat(e.target.value)} required error={mismatch ? t('Parollar bir xil emas') : null} />
            <button type="submit" className="btn btn-primary btn-block" disabled={busy || password.length < 8 || mismatch}>
              {busy ? t('Saqlanmoqda') : t('Parolni saqlash')}
            </button>
          </>
        )}
      </form>
    </div>
  )
}
