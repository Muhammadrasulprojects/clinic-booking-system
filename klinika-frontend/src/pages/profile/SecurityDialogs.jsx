import { useState } from 'react'
import { useAuth } from '../../auth/AuthContext.jsx'
import { securityApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Field from '../../components/Field.jsx'
import Alert from '../../components/Alert.jsx'
import Modal from '../../components/Modal.jsx'
import PasswordHint from '../../components/PasswordHint.jsx'
import { t } from '../../i18n/index.js'

/** Xavfsizlik oynalari: parolni almashtirish, ikki bosqichli kirishni yoqish/o'chirish, zaxira kodlar. */

export function PasswordDialog({ onClose, onDone }) {
  const { user, accept } = useAuth()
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
      // Server shu qurilma uchun yangi seans beradi: qayta kirish shart emas
      accept(await securityApi.changePassword(form.current, form.next))
      onDone()
    } catch (err) {
      setError(err.message)
      setBusy(false)
    }
  }

  return (
    <Modal title={t("Parolni o'zgartirish")} onClose={onClose}>
      <form className="stack" onSubmit={submit} noValidate>
        <Alert>{error}</Alert>
        <input type="text" name="username" autoComplete="username" value={user.email} readOnly hidden />
        <Field label={t('Joriy parol')} name="current" type="password" autoComplete="current-password" value={form.current} onChange={onChange} required />
        <Field label={t('Yangi parol')} name="next" type="password" autoComplete="new-password" value={form.next} onChange={onChange} required />
        <PasswordHint password={form.next} />
        <Field label={t('Parolni takrorlang')} name="repeat" type="password" autoComplete="new-password" value={form.repeat}
          onChange={onChange} required error={mismatch ? t('Parollar bir xil emas') : null} />
        <div className="modal-actions">
          <button type="button" className="btn btn-ghost" onClick={onClose}>{t('Bekor qilish')}</button>
          <button type="submit" className="btn btn-primary" disabled={busy || !form.current || form.next.length < 8 || mismatch}>
            {busy ? t('Saqlanmoqda') : t('Saqlash')}
          </button>
        </div>
      </form>
    </Modal>
  )
}

export function EnableTwoFactorDialog({ onClose }) {
  const { user, setUser } = useAuth()
  const { data: setup, error: setupError } = useLoad(() => securityApi.setupTwoFactor(), [])
  const [code, setCode] = useState('')
  const [codes, setCodes] = useState(null)
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)

  const submit = async (e) => {
    e.preventDefault()
    setBusy(true)
    setError(null)
    try {
      const res = await securityApi.enableTwoFactor(code)
      setCodes(res.codes)
      setUser({ ...user, twoFactorEnabled: true })
    } catch (err) {
      setError(err.message)
    } finally {
      setBusy(false)
    }
  }

  if (codes) return <CodesView codes={codes} onClose={onClose} />

  return (
    <Modal title={t('Ikki bosqichli kirishni yoqish')} onClose={onClose}>
      <form className="stack" onSubmit={submit} noValidate>
        <Alert>{setupError?.message || error}</Alert>
        <ol className="steps-list">
          <li>{t("Telefoningizga autentifikator ilovasini o'rnating: Google Authenticator, Microsoft Authenticator yoki boshqasi.")}</li>
          <li>{t("Ilovada \"+\" tugmasini bosib, QR-kodni skanerlang.")}</li>
          <li>{t("Ilova ko'rsatgan 6 xonali kodni kiriting.")}</li>
        </ol>
        {setup && (
          <div className="qr-box">
            <img src={`data:image/svg+xml;charset=utf-8,${encodeURIComponent(setup.qrSvg)}`} alt={t('QR-kod')} width="200" height="200" />
            <div className="small">
              <span className="muted">{t('Skanerlab bo\'lmasa, kalitni qo\'lda kiriting:')}</span>
              <code className="secret">{setup.secret}</code>
            </div>
          </div>
        )}
        <Field label={t('Ilovadagi kod')} name="code" inputMode="numeric" autoComplete="one-time-code" maxLength={7}
          value={code} onChange={(e) => setCode(e.target.value)} required />
        <div className="modal-actions">
          <button type="button" className="btn btn-ghost" onClick={onClose}>{t('Bekor qilish')}</button>
          <button type="submit" className="btn btn-primary" disabled={busy || !setup || code.replace(/\s/g, '').length !== 6}>
            {busy ? t('Tekshirilmoqda') : t('Yoqish')}
          </button>
        </div>
      </form>
    </Modal>
  )
}

/** Zaxira kodlar faqat bir marta ko'rsatiladi: nusxa olish va faylga saqlash. */
function CodesView({ codes, onClose }) {
  const [copied, setCopied] = useState(false)
  const text = codes.join('\n')
  const copy = async () => {
    try {
      await navigator.clipboard.writeText(text)
      setCopied(true)
    } catch {
      /* brauzer ruxsat bermadi: foydalanuvchi o'zi belgilab nusxa oladi */
    }
  }
  const download = () => {
    const url = URL.createObjectURL(new Blob([`BaxaMed — ${t('zaxira kodlar')}\n\n${text}\n`], { type: 'text/plain' }))
    const a = document.createElement('a')
    a.href = url
    a.download = 'baxamed-zaxira-kodlar.txt'
    a.click()
    setTimeout(() => URL.revokeObjectURL(url), 5000)
  }
  return (
    <Modal title={t('Zaxira kodlar')} onClose={onClose}>
      <div className="stack">
        <Alert tone="info">
          {t("Kodlarni xavfsiz joyda saqlang: telefon yo'qolsa, ular bilan kirasiz. Har bir kod bir marta ishlaydi. Bu oynani yopgach, ular boshqa ko'rsatilmaydi.")}
        </Alert>
        <ul className="recovery-codes">{codes.map((c) => <li key={c}><code>{c}</code></li>)}</ul>
        <div className="modal-actions">
          <button type="button" className="btn btn-ghost" onClick={copy}>{copied ? t('Nusxa olindi') : t('Nusxa olish')}</button>
          <button type="button" className="btn btn-ghost" onClick={download}>{t('Faylga saqlash')}</button>
          <button type="button" className="btn btn-primary" onClick={onClose}>{t('Saqladim')}</button>
        </div>
      </div>
    </Modal>
  )
}

export function DisableTwoFactorDialog({ onClose, onDone }) {
  const { user, setUser } = useAuth()
  const [form, setForm] = useState({ password: '', code: '' })
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  const onChange = (e) => setForm({ ...form, [e.target.name]: e.target.value })

  const submit = async (e) => {
    e.preventDefault()
    setBusy(true)
    setError(null)
    try {
      await securityApi.disableTwoFactor(form.password, form.code)
      setUser({ ...user, twoFactorEnabled: false })
      onDone()
    } catch (err) {
      setError(err.message)
      setBusy(false)
    }
  }

  return (
    <Modal title={t("Ikki bosqichli kirishni o'chirish")} onClose={onClose}>
      <form className="stack" onSubmit={submit} noValidate>
        <p className="muted">{t("Hisobingiz faqat parol bilan himoyalanib qoladi. Tasdiqlash uchun parol va ilovadagi kodni (yoki zaxira kodni) kiriting.")}</p>
        <Alert>{error}</Alert>
        <Field label={t('Parol')} name="password" type="password" autoComplete="current-password" value={form.password} onChange={onChange} required />
        <Field label={t('Kod')} name="code" autoComplete="one-time-code" value={form.code} onChange={onChange} required maxLength={12} />
        <div className="modal-actions">
          <button type="button" className="btn btn-ghost" onClick={onClose}>{t('Bekor qilish')}</button>
          <button type="submit" className="btn btn-danger" disabled={busy || !form.password || form.code.trim().length < 6}>
            {busy ? t('Tekshirilmoqda') : t("O'chirish")}
          </button>
        </div>
      </form>
    </Modal>
  )
}

export function RecoveryCodesDialog({ onClose }) {
  const [code, setCode] = useState('')
  const [codes, setCodes] = useState(null)
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)

  const submit = async (e) => {
    e.preventDefault()
    setBusy(true)
    setError(null)
    try {
      setCodes((await securityApi.newRecoveryCodes(code)).codes)
    } catch (err) {
      setError(err.message)
    } finally {
      setBusy(false)
    }
  }

  if (codes) return <CodesView codes={codes} onClose={onClose} />
  return (
    <Modal title={t('Yangi zaxira kodlar')} onClose={onClose}>
      <form className="stack" onSubmit={submit} noValidate>
        <p className="muted">{t("Eski zaxira kodlar ishlamay qoladi. Tasdiqlash uchun ilovadagi kodni kiriting.")}</p>
        <Alert>{error}</Alert>
        <Field label={t('Ilovadagi kod')} name="code" inputMode="numeric" autoComplete="one-time-code" maxLength={7}
          value={code} onChange={(e) => setCode(e.target.value)} required />
        <div className="modal-actions">
          <button type="button" className="btn btn-ghost" onClick={onClose}>{t('Bekor qilish')}</button>
          <button type="submit" className="btn btn-primary" disabled={busy || code.replace(/\s/g, '').length !== 6}>
            {busy ? t('Tekshirilmoqda') : t('Yaratish')}
          </button>
        </div>
      </form>
    </Modal>
  )
}
