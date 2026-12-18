import { useEffect, useState } from 'react'
import { adminApi } from '../../api/endpoints.js'
import { useAuth } from '../../auth/AuthContext.jsx'
import Alert from '../../components/Alert.jsx'
import Field from '../../components/Field.jsx'
import Loading from '../../components/Loading.jsx'
import ConfirmDialog from '../../components/ConfirmDialog.jsx'
import { formatDateTime, parseLocal } from '../../utils/format.js'
import { t } from '../../i18n/index.js'

const PRESETS = {
  gmail: { label: 'Gmail', host: 'smtp.gmail.com', port: 587, security: 'STARTTLS' },
  yandex: { label: 'Yandex', host: 'smtp.yandex.com', port: 465, security: 'SSL' },
  mailru: { label: 'Mail.ru', host: 'smtp.mail.ru', port: 465, security: 'SSL' },
}

const presetOf = (host) => Object.keys(PRESETS).find((k) => PRESETS[k].host === host.trim()) ?? 'other'

function toForm(v) {
  return {
    enabled: v.enabled || !v.host,
    host: v.host || PRESETS.gmail.host,
    port: v.port || 587,
    security: v.security || 'STARTTLS',
    username: v.username ?? '',
    password: '',
    fromName: v.fromName || 'BaxaMed klinikasi',
    fromAddress: v.fromAddress ?? '',
    to: '',
  }
}

/**
 * Admin → Tizim → Email (16.9). Ro'yxatdan o'tish kodi va parolni tiklash havolasi shu orqali boradi.
 * Gmail bilan: ilova paroli (16 belgi). Avval "Sinov xati yuborish", xat kelsa "Saqlash" — darhol ishlaydi,
 * .env faylini tahrirlash va saytni qayta ishga tushirish shart emas.
 */
export default function MailPanel() {
  const { user } = useAuth()
  const [view, setView] = useState(null)
  const [form, setForm] = useState(null)
  const [error, setError] = useState(null)
  const [fieldErrors, setFieldErrors] = useState({})
  const [notice, setNotice] = useState(null)
  const [result, setResult] = useState(null)
  const [busy, setBusy] = useState(null)
  const [confirmReset, setConfirmReset] = useState(false)

  const fill = (v) => {
    setView(v)
    setForm(toForm(v))
  }

  useEffect(() => {
    let live = true
    adminApi.mailSettings().then((v) => live && fill(v)).catch((err) => live && setError(err.message))
    return () => {
      live = false
    }
  }, [])

  if (!view || !form) {
    return (
      <section className="panel stack" id="email">
        <h2>{t('Email (pochta)')}</h2>
        {error ? <Alert>{error}</Alert> : <Loading />}
      </section>
    )
  }

  const set = (patch) => {
    setForm((f) => ({ ...f, ...patch }))
    setResult(null)
  }
  const onChange = (e) => set({ [e.target.name]: e.target.type === 'checkbox' ? e.target.checked : e.target.value })
  const fe = (key) => fieldErrors[key] ?? fieldErrors[`settings.${key}`]
  const payload = () => ({
    enabled: form.enabled,
    host: form.host.trim(),
    port: Number(form.port) || null,
    security: form.security,
    username: form.username.trim(),
    password: form.password,
    fromName: form.fromName.trim(),
    fromAddress: form.fromAddress.trim() || null,
  })
  const preset = presetOf(form.host)
  const isGmail = /gmail/i.test(form.host)
  const loginIsEmail = form.username.includes('@')
  const personal = preset !== 'other' && loginIsEmail
  const testTo = form.to.trim() || (loginIsEmail ? form.username.trim() : user.email)
  const failedLast = view.lastFailure
    && (!view.lastSuccessAt || parseLocal(view.lastFailure.at) >= parseLocal(view.lastSuccessAt))

  const test = async () => {
    setBusy('test')
    setResult(null)
    setError(null)
    setNotice(null)
    setFieldErrors({})
    try {
      setResult(await adminApi.testMailSettings(payload(), testTo))
    } catch (err) {
      setError(err.message)
      setFieldErrors(err.fieldErrors ?? {})
    } finally {
      setBusy(null)
    }
  }

  const save = async (e) => {
    e.preventDefault()
    setBusy('save')
    setError(null)
    setNotice(null)
    setFieldErrors({})
    try {
      const v = await adminApi.saveMailSettings(payload())
      fill(v)
      setNotice(v.ready
        ? t("Saqlandi. Email ishlayapti: saytda ro'yxatdan o'tish va parolni email orqali tiklash ochiq.")
        : t("Saqlandi. Email o'chiq: bemorlar kodsiz ro'yxatdan o'tadi."))
    } catch (err) {
      setError(err.message)
      setFieldErrors(err.fieldErrors ?? {})
    } finally {
      setBusy(null)
    }
  }

  return (
    <section className="panel stack" id="email" aria-labelledby="mail-title">
      <div className="page-head">
        <h2 id="mail-title">{t('Email (pochta)')}</h2>
        <span className={`badge ${!view.ready ? 'badge-muted' : failedLast ? 'badge-danger' : 'badge-confirmed'}`}>
          {!view.ready ? t("O'chiq") : failedLast ? t('Xato') : t('Ishlayapti')}
        </span>
      </div>

      {!view.ready ? (
        <Alert tone="info">
          {t("Email o'chiq: bemorlar emailni tasdiqlamasdan ro'yxatdan o'tmoqda, parolni email orqali tiklab bo'lmaydi. Quyida Gmail bilan 2 daqiqada sozlang.")}
        </Alert>
      ) : failedLast ? (
        <Alert>
          {t('Oxirgi xat yuborilmadi ({0}): {1}', { 0: formatDateTime(view.lastFailure.at), 1: t(view.lastFailure.message) })}
        </Alert>
      ) : (
        <Alert tone="success">
          {t('Email ishlayapti: tasdiqlash kodlari va parolni tiklash havolalari {0} manzilidan yuboriladi.', { 0: view.fromAddress })}
          {view.lastSuccessAt && ` ${t('Oxirgi xat: {0}.', { 0: formatDateTime(view.lastSuccessAt) })}`}
        </Alert>
      )}
      <p className="muted small measure">
        {view.source === 'admin'
          ? t('Sozlama shu sahifada saqlangan va .env faylidagidan ustun turadi.')
          : t(".env faylidagi sozlama ishlayapti. Shu yerda saqlasangiz, yangisi saytni qayta ishga tushirmasdan darhol ishlaydi.")}
      </p>

      <Alert tone="success" onClose={() => setNotice(null)}>{notice}</Alert>
      <Alert onClose={() => setError(null)}>{error}</Alert>

      <form className="stack" onSubmit={save} noValidate>
        <div className="chips" role="group" aria-label={t('Pochta xizmati')}>
          {Object.entries(PRESETS).map(([key, p]) => (
            <button key={key} type="button" className={`chip${preset === key ? ' is-active' : ''}`} aria-pressed={preset === key}
              onClick={() => set({ host: p.host, port: p.port, security: p.security })}>
              {p.label}
            </button>
          ))}
          <button type="button" className={`chip${preset === 'other' ? ' is-active' : ''}`} aria-pressed={preset === 'other'}
            onClick={() => set({ host: preset === 'other' ? form.host : '' })}>
            {t('Boshqa')}
          </button>
        </div>

        {isGmail && (
          <details className="copy-box" open={!view.passwordSet}>
            <summary>{t('Gmail uchun ilova paroli qanday olinadi')}</summary>
            <ol className="muted small restore-steps">
              <li>{t("Google hisobingizda 2 bosqichli tekshiruvni yoqing (Hisob → Xavfsizlik).")}</li>
              <li>
                {t('Ilova parollari sahifasini oching:')}{' '}
                <a href="https://myaccount.google.com/apppasswords" target="_blank" rel="noreferrer">myaccount.google.com/apppasswords</a>
              </li>
              <li>{t("Nom yozing (masalan, BaxaMed) va \"Yaratish\" tugmasini bosing: 16 belgili parol chiqadi.")}</li>
              <li>{t("Quyida Login: Gmail manzilingiz, Parol: o'sha 16 belgi. Oddiy Gmail parolingiz ishlamaydi.")}</li>
            </ol>
          </details>
        )}

        <label className="checkbox">
          <input type="checkbox" name="enabled" checked={form.enabled} onChange={onChange} />
          {t('Email yuborish yoqilgan')}
        </label>

        <div className="form-grid">
          <Field label={t('Pochta serveri (SMTP)')} name="host" value={form.host} onChange={onChange} error={fe('host')}
            placeholder="smtp.gmail.com" autoComplete="off" />
          <div className="form-grid">
            <Field label={t('Port')} name="port" type="number" min={1} max={65535} value={form.port} onChange={onChange}
              error={fe('port')} />
            <Field label={t('Shifrlash')} name="security" as="select" value={form.security} onChange={onChange}>
              <option value="STARTTLS">STARTTLS (587)</option>
              <option value="SSL">SSL (465)</option>
              <option value="NONE">{t("Yo'q")}</option>
            </Field>
          </div>
          <Field label={t('Login (email)')} name="username" type="email" value={form.username} onChange={onChange}
            error={fe('username')} placeholder="klinika@gmail.com" autoComplete="off" />
          <Field label={isGmail ? t('Ilova paroli (16 belgi)') : t('Parol')} name="password" type="password" value={form.password}
            onChange={onChange} error={fe('password')} autoComplete="new-password"
            placeholder={view.passwordSet ? t('•••••••• (saqlangan)') : ''}
            hint={view.passwordSet ? t("Bo'sh qoldirsangiz, saqlangan parol o'zgarmaydi") : null} />
          <Field label={t("Jo'natuvchi nomi")} name="fromName" value={form.fromName} onChange={onChange} error={fe('fromName')} />
          <Field label={t("Jo'natuvchi manzili (Kimdan)")} name="fromAddress" type="email" value={personal ? form.username : form.fromAddress}
            onChange={onChange} error={fe('fromAddress')} disabled={personal}
            hint={personal ? t('Gmail, Yandex va Mail.ru faqat login manzilidan yuboradi') : null} />
          <Field label={t('Sinov xati qayerga')} name="to" type="email" value={form.to} onChange={onChange} placeholder={testTo}
            error={fe('to')} hint={t("Bo'sh bo'lsa: {0}", { 0: testTo })} />
        </div>

        <div className="row-actions">
          <button type="button" className="btn btn-ghost" onClick={test} disabled={busy !== null || !form.host.trim()}>
            {busy === 'test' ? t('Yuborilmoqda') : t('Sinov xati yuborish')}
          </button>
          <button type="submit" className="btn btn-primary" disabled={busy !== null}>
            {busy === 'save' ? t('Saqlanmoqda') : t('Saqlash')}
          </button>
          {view.source === 'admin' && (
            <button type="button" className="btn btn-ghost" onClick={() => setConfirmReset(true)} disabled={busy !== null}>
              {t('.env sozlamasiga qaytarish')}
            </button>
          )}
        </div>

        {result && (
          result.ok ? (
            <Alert tone="success">
              {t("Sinov xati {0} manziliga yuborildi. Pochtangizni (va \"Spam\" papkasini) tekshiring, xat kelgan bo'lsa \"Saqlash\"ni bosing.", { 0: result.to })}
            </Alert>
          ) : (
            <div className="alert alert-error" role="alert">
              <span>
                {result.message}
                {result.detail && (
                  <details>
                    <summary>{t('Server javobi')}</summary>
                    <pre className="code-block">{result.detail}</pre>
                  </details>
                )}
              </span>
            </div>
          )
        )}
      </form>

      {confirmReset && (
        <ConfirmDialog
          title={t('.env sozlamasiga qaytarish')}
          confirmText={t('Qaytarish')}
          onClose={() => setConfirmReset(false)}
          onConfirm={async () => {
            fill(await adminApi.resetMailSettings())
            setNotice(t("Shu sahifadagi sozlama o'chirildi: endi .env faylidagi qiymatlar ishlaydi."))
          }}
        >
          {t("Shu sahifada saqlangan email sozlamasi o'chiriladi va .env faylidagi (MAIL_*) qiymatlar ishlaydi. Agar u yerda email sozlanmagan bo'lsa, bemorlar kodsiz ro'yxatdan o'tadi.")}
        </ConfirmDialog>
      )}
    </section>
  )
}
