import { useState } from 'react'
import { useAuth } from '../../auth/AuthContext.jsx'
import { portalApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Alert from '../../components/Alert.jsx'
import ConfirmDialog from '../../components/ConfirmDialog.jsx'
import { t } from '../../i18n/index.js'

/**
 * Telefon kalendariga obuna: qabullar Google/Apple/Outlook kalendarida o'zi paydo bo'ladi va yangilanadi.
 * Havolada maxfiy kalit bor: uni boshqalarga bermaslik kerak, kerak bo'lsa yangilanadi.
 */
export default function CalendarSection() {
  const { user } = useAuth()
  const { data, error, reload } = useLoad(() => portalApi.calendar(), [])
  const [busy, setBusy] = useState(false)
  const [actionError, setActionError] = useState(null)
  const [copied, setCopied] = useState(false)
  const [confirm, setConfirm] = useState(null) // 'renew' | 'off'

  const run = async (action) => {
    setBusy(true)
    setActionError(null)
    try {
      await action()
      setCopied(false)
      reload()
    } catch (err) {
      setActionError(err.message)
    } finally {
      setBusy(false)
    }
  }

  const copy = async () => {
    try {
      await navigator.clipboard.writeText(data.url)
      setCopied(true)
    } catch {
      /* foydalanuvchi o'zi belgilab nusxa oladi */
    }
  }

  const google = data?.webcalUrl && `https://calendar.google.com/calendar/r?cid=${encodeURIComponent(data.webcalUrl)}`

  return (
    <section className="panel stack profile-section" id="calendar" aria-labelledby="calendar-title">
      <div>
        <h2 id="calendar-title" className="h3">{t('Telefon kalendari')}</h2>
        <p className="muted small">
          {user.role === 'DOCTOR'
            ? t("Qabullaringiz jadvali telefoningiz kalendarida ko'rinadi va o'zi yangilanib turadi. Bemorlarning faqat familiyasi va ism harfi ko'rsatiladi, tashxis yo'q.")
            : t("Qabullaringiz Google, Apple yoki Outlook kalendarida o'zi paydo bo'ladi: shifokor, xona va manzil bilan. Bir kun va 2 soat oldin eslatma keladi, bekor qilingan qabul kalendardan o'chadi.")}
        </p>
      </div>
      <CalendarPreview doctor={user.role === 'DOCTOR'} />
      <Alert>{error?.message || actionError}</Alert>
      {data && !data.url && (
        <div>
          <button type="button" className="btn btn-primary" disabled={busy} onClick={() => run(portalApi.newCalendarLink)}>
            {t('Kalendarni ulash')}
          </button>
        </div>
      )}
      {data?.url && (
        <div className="stack">
          <div className="row-actions">
            <a className="btn btn-primary btn-sm" href={google} target="_blank" rel="noreferrer">{t("Google Kalendarga qo'shish")}</a>
            <a className="btn btn-ghost btn-sm" href={data.webcalUrl}>{t('Apple / Outlook')}</a>
          </div>
          <div className="copy-row">
            <input type="text" readOnly value={data.url} aria-label={t('Kalendar havolasi')} onFocus={(e) => e.target.select()} />
            <button type="button" className="btn btn-ghost btn-sm" onClick={copy}>{copied ? t('Nusxa olindi') : t('Nusxa olish')}</button>
          </div>
          <p className="muted small">
            {t("Havolani hech kimga bermang: unda qabullaringiz ko'rinadi. Kalendar ilovasi uni internet orqali ochadi, shuning uchun sayt internetda (domen bilan) ishlashi kerak.")}
          </p>
          <details className="cal-help">
            <summary>{t("Qanday ulanadi?")}</summary>
            <ol>
              <li>{t("Android / Google: “Google Kalendarga qo'shish” tugmasini bosing va “Qo'shish”ni tasdiqlang. Telefondagi Google Kalendar ilovasida: Sozlamalar → BaxaMed → Sinxronlash yoqilgan bo'lsin.")}</li>
              <li>{t("iPhone / Mac: “Apple / Outlook” tugmasini bosing va “Obuna bo'lish”ni tanlang.")}</li>
              <li>{t("Outlook: Kalendar qo'shish → Internetdan, so'ng yuqoridagi havolani qo'ying.")}</li>
            </ol>
            <p className="muted small">{t("Google kalendari obunani bir necha soatda bir yangilaydi: yangi qabul darhol emas, biroz keyin ko'rinishi mumkin.")}</p>
          </details>
          <div className="row-actions">
            <button type="button" className="btn btn-ghost btn-sm" disabled={busy} onClick={() => setConfirm('renew')}>{t('Yangi havola')}</button>
            <button type="button" className="btn btn-ghost btn-sm" disabled={busy} onClick={() => setConfirm('off')}>{t("O'chirish")}</button>
          </div>
        </div>
      )}
      {confirm && (
        <ConfirmDialog
          title={confirm === 'renew' ? t('Yangi havola') : t("Kalendarni o'chirish")}
          confirmText={confirm === 'renew' ? t('Yangilash') : t("O'chirish")}
          danger={confirm === 'off'}
          onClose={() => setConfirm(null)}
          onConfirm={() => run(confirm === 'renew' ? portalApi.newCalendarLink : portalApi.disableCalendar)}
        >
          {t("Eski havola darhol ishlamay qoladi. Telefoningizdagi kalendarni yangi havola bilan qayta qo'shishingiz kerak bo'ladi.")}
        </ConfirmDialog>
      )}
    </section>
  )
}

/** Kalendarda voqea qanday ko'rinishi: namuna (haqiqiy ma'lumot emas). */
function CalendarPreview({ doctor }) {
  return (
    <div className="cal-preview" aria-label={t("Kalendarda shunday ko'rinadi")}>
      <p className="cal-preview-title">{t("Kalendarda shunday ko'rinadi")}</p>
      <div className="cal-preview-row">
        <div className="cal-preview-day" aria-hidden="true"><span>{t("Dek")}</span><strong>18</strong></div>
        <div className="cal-preview-event">
          <strong>{doctor ? t("🩺 Aliyev V. · Konsultatsiya") : t("🩺 Qabul: Kardiologiya · Karimov A.")}</strong>
          <span>10:00 – 10:30 · {doctor ? 'BaxaMed' : t("BaxaMed klinikasi, Toshkent")}</span>
          <span>{doctor ? t("🔔 15 daqiqa oldin") : t("🔔 1 kun va 2 soat oldin")}</span>
        </div>
      </div>
      <p className="cal-preview-legend muted small">
        {t("🩺 tasdiqlangan · ⏳ shifokor tasdiqlashi kutilmoqda · ✅ bo'lib o'tgan. Bekor qilingan qabul kalendardan o'chadi.")}
      </p>
    </div>
  )
}
