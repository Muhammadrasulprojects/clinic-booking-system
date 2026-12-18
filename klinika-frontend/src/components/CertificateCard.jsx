import Qr from './Qr.jsx'
import { formatDate, formatTime, toISODate } from '../utils/format.js'
import { t } from '../i18n/index.js'

/**
 * Ma'lumotnoma kartasi (16.11): tekshiruv sahifasi, bemor, shifokor va admin ro'yxatlarida bosilganda bir xil
 * ko'rinish. Holat (haqiqiy / muddati tugagan / hali kuchga kirmagan / bekor qilingan) rang va belgi bilan,
 * amal qilish muddati qolgan kunlar bilan, kerak bo'lsa matni, QR-kodi va amallari.
 *
 * public=true: ochiq tekshiruv sahifasi — ism qisqartirilgan, matn va bekor qilish sababi ko'rsatilmaydi.
 */
export function certState(c) {
  if (c.state && c.state !== 'NOT_FOUND') return c.state
  if (c.revoked) return 'REVOKED'
  const today = toISODate(new Date())
  if (c.validTo && c.validTo < today) return 'EXPIRED'
  if (c.validFrom && c.validFrom > today) return 'UPCOMING'
  return 'VALID'
}

const STATES = {
  VALID: { icon: '✓', label: () => t("Ma'lumotnoma haqiqiy"), hint: () => t("Hujjat klinikamiz tomonidan berilgan va kuchda.") },
  UPCOMING: { icon: '✓', label: () => t("Haqiqiy, hali kuchga kirmagan"), hint: () => t("Hujjat haqiqiy, amal qilish muddati keyinroq boshlanadi.") },
  EXPIRED: { icon: '!', label: () => t("Haqiqiy, muddati tugagan"), hint: () => t("Hujjat klinikamiz tomonidan berilgan, lekin amal qilish muddati o'tgan.") },
  REVOKED: { icon: '✗', label: () => t("Ma'lumotnoma bekor qilingan"), hint: () => t("Shifokor yoki klinika bu hujjatni bekor qilgan: u kuchga ega emas.") },
}

/** Sana yil va vaqt bilan: "16-dekabr 2026, 10:30" */
function stamp(value) {
  return `${formatDate(value)}, ${formatTime(value)}`
}

function nowLocal() {
  const d = new Date()
  return `${toISODate(d)}T${String(d.getHours()).padStart(2, '0')}:${String(d.getMinutes()).padStart(2, '0')}`
}

export function verifyUrl(token) {
  return `${window.location.origin}/verify/${token}`
}

export default function CertificateCard({ cert, isPublic = false, showQr = false, actions = null }) {
  const state = certState(cert)
  const s = STATES[state] ?? STATES.VALID
  const person = isPublic ? cert.personMasked : cert.personName
  return (
    <article className={`cert-card is-${state.toLowerCase()}`} aria-labelledby={`cert-${cert.number}`}>
      <header className="cert-card-head">
        <span className="cert-seal" aria-hidden="true">{s.icon}</span>
        <div className="cert-card-titles">
          <p className="cert-card-state">{s.label()}</p>
          <h2 id={`cert-${cert.number}`} className="h3">{cert.title}</h2>
          <p className="muted small">№ {cert.number}</p>
        </div>
      </header>
      <p className="cert-card-hint">{s.hint()}</p>

      <dl className="cert-facts">
        <div><dt>{t("Kimga")}</dt><dd>{person}</dd></div>
        <div><dt>{t("Shifokor")}</dt><dd>{cert.doctorName}{cert.specialty && <span className="muted small"> · {cert.specialty}</span>}</dd></div>
        <div><dt>{t("Berilgan")}</dt><dd>{stamp(cert.issuedAt)}</dd></div>
        {cert.revokedAt && <div><dt>{t("Bekor qilingan")}</dt><dd>{stamp(cert.revokedAt)}</dd></div>}
      </dl>

      {(cert.validFrom || cert.validTo) && <Validity from={cert.validFrom} to={cert.validTo} state={state} />}

      {!isPublic && cert.revokedReason && (
        <p className="cert-card-reason"><strong>{t("Bekor qilish sababi")}:</strong> {cert.revokedReason}</p>
      )}

      {!isPublic && cert.body && (
        <div className="cert-card-body">
          <p className="cert-card-label">{t("Hujjat matni")}</p>
          <p>{cert.body}</p>
        </div>
      )}

      {showQr && cert.token && (
        <div className="cert-card-qr">
          <Qr value={verifyUrl(cert.token)} label={t("{0} ma'lumotnomasining QR-kodi", { 0: cert.number })} />
          <p className="muted small">{t("Ish yoki o'qish joyida shu QR-kodni telefon kamerasi bilan skanerlab, hujjat haqiqiyligini tekshirishadi.")}</p>
        </div>
      )}

      {actions && <div className="row-actions">{actions}</div>}

      <footer className="cert-card-foot">
        <span>BaxaMed</span>
        {isPublic && <span>{t("Tekshirildi: {0}", { 0: stamp(nowLocal()) })}</span>}
      </footer>
    </article>
  )
}

/** Amal qilish muddati: sanalar va (bugun ichida bo'lsa) qolgan kunlar chizig'i. */
function Validity({ from, to, state }) {
  const day = 86400000
  const start = from ? new Date(`${from}T00:00:00`).getTime() : null
  const end = to ? new Date(`${to}T23:59:59`).getTime() : null
  const now = Date.now()
  let percent = null
  let note = null
  if (start && end && end > start) {
    percent = Math.min(100, Math.max(0, ((now - start) / (end - start)) * 100))
    if (state === 'VALID' || state === 'UPCOMING') {
      const left = Math.ceil((end - now) / day)
      note = state === 'UPCOMING'
        ? t("{0} kundan keyin boshlanadi", { 0: Math.ceil((start - now) / day) })
        : t("Yana {0} kun amal qiladi", { 0: Math.max(left, 1) })
    }
  }
  return (
    <div className="cert-validity">
      <div className="cert-validity-row">
        <span className="cert-card-label">{t("Amal qilish muddati")}</span>
        <span>{from ? formatDate(from) : '…'} – {to ? formatDate(to) : '…'}</span>
      </div>
      {percent !== null && (
        <div className="cert-validity-bar" role="presentation"><span style={{ width: `${percent}%` }} /></div>
      )}
      {note && <p className="muted small">{note}</p>}
    </div>
  )
}
