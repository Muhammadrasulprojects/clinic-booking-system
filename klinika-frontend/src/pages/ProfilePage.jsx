import { useEffect, useState } from 'react'
import { useLocation } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext.jsx'
import { familyApi, profileApi } from '../api/endpoints.js'
import { useLoad } from '../hooks/useLoad.js'
import Field from '../components/Field.jsx'
import Alert from '../components/Alert.jsx'
import Modal from '../components/Modal.jsx'
import ConfirmDialog from '../components/ConfirmDialog.jsx'
import { RELATIONS, formatAge, relationLabel, toISODate } from '../utils/format.js'
import { t } from '../i18n/index.js'
import SecuritySection from './profile/SecuritySection.jsx'
import CalendarSection from './profile/CalendarSection.jsx'
import InviteSection from './profile/InviteSection.jsx'
import PaymentsSection from './profile/PaymentsSection.jsx'

export default function ProfilePage() {
  const { user, setUser } = useAuth()
  const [form, setForm] = useState({ fullName: user.fullName, phone: user.phone ?? '' })
  const [fieldErrors, setFieldErrors] = useState({})
  const [message, setMessage] = useState(null)
  const [busy, setBusy] = useState(false)
  const { hash } = useLocation()

  useEffect(() => {
    if (hash) document.getElementById(hash.slice(1))?.scrollIntoView({ block: 'start' })
  }, [hash])

  const onChange = (e) => {
    setForm({ ...form, [e.target.name]: e.target.value })
    setMessage(null)
  }

  const onSubmit = async (e) => {
    e.preventDefault()
    setBusy(true)
    setFieldErrors({})
    try {
      const updated = await profileApi.update({ fullName: form.fullName, phone: form.phone || null })
      setUser(updated)
      setMessage({ tone: 'success', text: t("O'zgarishlar saqlandi") })
    } catch (err) {
      setFieldErrors(err.fieldErrors ?? {})
      setMessage({ tone: 'error', text: err.message })
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="container page narrow">
      <h1>{t('Profil')}</h1>
      <form className="panel stack" onSubmit={onSubmit} noValidate>
        <div className="field">
          <span className="field-label">{t("Email")}</span>
          <p className="static-value">{user.email}</p>
        </div>
        <Field label={t('Ism va familiya')} name="fullName" value={form.fullName} onChange={onChange} error={fieldErrors.fullName}
          disabled={user.demo} />
        <Field label={t('Telefon')} name="phone" type="tel" value={form.phone} onChange={onChange} error={fieldErrors.phone}
          disabled={user.demo} />
        {message && <Alert tone={message.tone}>{message.text}</Alert>}
        {user.demo ? (
          <p className="muted small">{t("Demo akkauntda ism, parol, ikki bosqichli kirish va Telegram o'zgartirilmaydi: unga boshqa mehmonlar ham kiradi.")}</p>
        ) : (
          <div>
            <button type="submit" className="btn btn-primary" disabled={busy}>
              {busy ? t('Saqlanmoqda') : t('Saqlash')}
            </button>
          </div>
        )}
      </form>

      {user.role === 'PATIENT' && <FamilySection />}
      {user.role === 'PATIENT' && <PaymentsSection />}
      {user.role === 'PATIENT' && <InviteSection />}
      {!user.demo && <SecuritySection />}
      {(user.role === 'PATIENT' || user.role === 'DOCTOR') && <CalendarSection />}
      {!user.demo && <TelegramSection />}
    </div>
  )
}

// ===================== Oila a'zolari =====================

const EMPTY_MEMBER = { fullName: '', birthDate: '', relation: 'CHILD' }

function FamilySection() {
  const { data, error, reload } = useLoad(() => familyApi.list(), [])
  const [editing, setEditing] = useState(null) // null | { id?, fullName, birthDate, relation }
  const [toRemove, setToRemove] = useState(null)

  return (
    <section className="panel stack profile-section" id="family" aria-labelledby="family-title">
      <div className="section-head">
        <div>
          <h2 id="family-title" className="h3">{t("Oila a'zolari")}</h2>
          <p className="muted small">
            {t("Farzandingiz yoki ota-onangizni qo'shing va ularni o'z akkauntingizdan qabulga yozing. Ularning tibbiy kartasi ham shu yerda ko'rinadi.")}
          </p>
        </div>
        <button type="button" className="btn btn-ghost btn-sm" onClick={() => setEditing(EMPTY_MEMBER)}>
          {t("Qo'shish")}
        </button>
      </div>

      <Alert>{error?.message}</Alert>

      {data?.length === 0 ? (
        <p className="muted">{t("Hali hech kim qo'shilmagan.")}</p>
      ) : (
        <ul className="member-list">
          {data?.map((m) => (
            <li key={m.id}>
              <div>
                <strong>{m.fullName}</strong>
                <span className="muted small">{relationLabel(m.relation)}, {formatAge(m.birthDate)}</span>
              </div>
              <div className="member-actions">
                <button type="button" className="btn btn-ghost btn-sm" onClick={() => setEditing(m)}>
                  {t('Tahrirlash')}
                </button>
                <button type="button" className="btn btn-ghost btn-sm text-danger" onClick={() => setToRemove(m)}>
                  {t("O'chirish")}
                </button>
              </div>
            </li>
          ))}
        </ul>
      )}

      {editing && (
        <MemberDialog
          member={editing}
          onClose={() => setEditing(null)}
          onDone={() => {
            setEditing(null)
            reload()
          }}
        />
      )}

      {toRemove && (
        <ConfirmDialog
          title={t("Oila a'zosini o'chirish")}
          confirmText={t("O'chirish")}
          danger
          onClose={() => setToRemove(null)}
          onConfirm={async () => {
            await familyApi.remove(toRemove.id)
            reload()
          }}
        >
          {t("{name} ro'yxatdan o'chiriladi. Qabullari bo'lgan oila a'zosini o'chirib bo'lmaydi.", { name: toRemove.fullName })}
        </ConfirmDialog>
      )}
    </section>
  )
}

function MemberDialog({ member, onClose, onDone }) {
  const [form, setForm] = useState({ fullName: member.fullName, birthDate: member.birthDate, relation: member.relation })
  const [fieldErrors, setFieldErrors] = useState({})
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  const onChange = (e) => setForm({ ...form, [e.target.name]: e.target.value })

  const submit = async (e) => {
    e.preventDefault()
    setBusy(true)
    setError(null)
    setFieldErrors({})
    try {
      const body = { ...form, birthDate: form.birthDate || null }
      if (member.id) await familyApi.update(member.id, body)
      else await familyApi.create(body)
      onDone()
    } catch (err) {
      setError(err.message)
      setFieldErrors(err.fieldErrors ?? {})
      setBusy(false)
    }
  }

  return (
    <Modal
      title={member.id ? t("Oila a'zosini tahrirlash") : t("Oila a'zosini qo'shish")}
      onClose={onClose}
      footer={
        <>
          <button type="button" className="btn btn-ghost" onClick={onClose} disabled={busy}>
            {t('Ortga')}
          </button>
          <button type="submit" form="member-form" className="btn btn-primary" disabled={busy}>
            {busy ? t('Saqlanmoqda') : t('Saqlash')}
          </button>
        </>
      }
    >
      <form id="member-form" className="stack" onSubmit={submit} noValidate>
        <Alert>{error}</Alert>
        <Field label={t('Ism va familiya')} name="fullName" value={form.fullName} onChange={onChange} error={fieldErrors.fullName} />
        <Field label={t("Tug'ilgan sana")} name="birthDate" type="date" max={toISODate(new Date())} value={form.birthDate}
          onChange={onChange} error={fieldErrors.birthDate} />
        <div className="field">
          <label htmlFor="relation">{t('Kim')}</label>
          <select id="relation" name="relation" value={form.relation} onChange={onChange}>
            {RELATIONS.map((r) => (
              <option key={r.key} value={r.key}>{t(r.label)}</option>
            ))}
          </select>
        </div>
      </form>
    </Modal>
  )
}

// ===================== Telegram =====================

function TelegramSection() {
  const { data: status, error, reload } = useLoad(() => profileApi.telegram(), [])
  const [link, setLink] = useState(null)
  const [busy, setBusy] = useState(false)
  const [actionError, setActionError] = useState(null)

  const run = async (action) => {
    setBusy(true)
    setActionError(null)
    try {
      await action()
    } catch (err) {
      setActionError(err.message)
    } finally {
      setBusy(false)
    }
  }

  const connect = () => run(async () => {
    const res = await profileApi.telegramLink()
    setLink(res.url)
  })

  const disconnect = () => run(async () => {
    await profileApi.telegramUnlink()
    setLink(null)
    reload()
  })

  return (
    <section className="panel stack profile-section" aria-labelledby="telegram-title">
      <div>
        <h2 id="telegram-title" className="h3">{t("Telegram")}</h2>
        <p className="muted small">
          {t("Qabul tasdig'i, eslatma va bekor qilish xabarlari Telegram'ga ham keladi. Botda /qabullar buyrug'i yaqin qabullaringizni ko'rsatadi.")}
        </p>
      </div>
      <Alert>{error?.message || actionError}</Alert>

      {!status ? null : !status.available ? (
        <p className="muted">{t('Telegram bot hozircha ulanmagan. Xabarlar email orqali keladi.')}</p>
      ) : status.linked ? (
        <div className="telegram-row">
          <span className="badge badge-confirmed">{t('Ulangan')}</span>
          <span className="muted">@{status.botUsername}</span>
          <button type="button" className="btn btn-ghost btn-sm" disabled={busy} onClick={disconnect}>
            {t('Uzish')}
          </button>
        </div>
      ) : link ? (
        <div className="stack">
          <p>
            {t("Havolani oching va Telegram'da \"Start\" tugmasini bosing. Havola 15 daqiqa amal qiladi.")}
          </p>
          <div className="telegram-row">
            <a href={link} target="_blank" rel="noreferrer" className="btn btn-primary">
              {t("Telegram'da ochish")}
            </a>
            <button type="button" className="btn btn-ghost" onClick={reload}>
              {t('Ulandimi? Tekshirish')}
            </button>
          </div>
        </div>
      ) : (
        <div>
          <button type="button" className="btn btn-primary" disabled={busy} onClick={connect}>
            {t('Telegramni ulash')}
          </button>
        </div>
      )}
    </section>
  )
}
