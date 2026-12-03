import { useState } from 'react'
import { useAuth } from '../auth/AuthContext.jsx'
import { securityApi } from '../api/endpoints.js'
import Field from './Field.jsx'
import Alert from './Alert.jsx'
import PasswordHint from './PasswordHint.jsx'
import { t } from '../i18n/index.js'

/**
 * Admin vaqtinchalik parol bergan: foydalanuvchi o'z parolini qo'ymaguncha boshqa sahifalar ochilmaydi.
 * Vaqtinchalik parolni admin ko'rgan, shuning uchun u faqat bir martalik kirish uchun.
 */
export default function ForcePasswordChange() {
  const { user, accept, logout } = useAuth()
  const [form, setForm] = useState({ current: '', next: '', repeat: '' })
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  const mismatch = form.repeat.length > 0 && form.repeat !== form.next
  const onChange = (e) => setForm({ ...form, [e.target.name]: e.target.value })

  const submit = async (e) => {
    e.preventDefault()
    if (mismatch) return
    setBusy(true)
    setError(null)
    try {
      accept(await securityApi.changePassword(form.current, form.next))
    } catch (err) {
      setError(err.message)
      setBusy(false)
    }
  }

  return (
    <div className="container page auth-page">
      <form className="auth-card" onSubmit={submit} noValidate>
        <h1>{t("Yangi parol qo'ying")}</h1>
        <p className="muted">{t("Siz admin bergan vaqtinchalik parol bilan kirdingiz. Davom etish uchun o'zingiz biladigan yangi parol qo'ying. Uni hech kim, admin ham ko'rmaydi.")}</p>
        <Alert>{error}</Alert>
        <input type="text" name="username" autoComplete="username" value={user.email} readOnly hidden />
        <Field label={t("Vaqtinchalik parol")} name="current" type="password" autoComplete="current-password"
          value={form.current} onChange={onChange} required />
        <Field label={t('Yangi parol')} name="next" type="password" autoComplete="new-password" value={form.next} onChange={onChange} required />
        <PasswordHint password={form.next} />
        <Field label={t('Parolni takrorlang')} name="repeat" type="password" autoComplete="new-password" value={form.repeat}
          onChange={onChange} required error={mismatch ? t('Parollar bir xil emas') : null} />
        <button type="submit" className="btn btn-primary btn-block" disabled={busy || !form.current || form.next.length < 8 || mismatch}>
          {busy ? t('Saqlanmoqda') : t('Saqlash va davom etish')}
        </button>
        <button type="button" className="btn btn-ghost btn-block" onClick={logout}>{t('Chiqish')}</button>
      </form>
    </div>
  )
}
