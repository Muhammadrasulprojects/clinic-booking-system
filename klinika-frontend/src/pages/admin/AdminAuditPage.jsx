import { useEffect, useState } from 'react'
import { adminApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import { useReportDemo } from '../../utils/reportWorld.js'
import WorldSwitch from '../../components/WorldSwitch.jsx'
import Pagination from '../../components/Pagination.jsx'
import Loading from '../../components/Loading.jsx'
import Alert from '../../components/Alert.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import Field from '../../components/Field.jsx'
import { ROLE_LABELS, formatDayMonth, formatTime } from '../../utils/format.js'
import { t } from '../../i18n/index.js'
import { ROUTE_LABELS } from './auditRoutes.js'

// Backenddagi AuditAction bilan bir xil. tone: e'tibor talab qiladigan amallar ajratib ko'rsatiladi.
export const AUDIT_ACTIONS = {
  RECORD_CREATED: { label: t("Tibbiy karta to'ldirildi"), tone: 'confirmed' },
  RECORD_UPDATED: { label: t("Tibbiy karta tahrirlandi"), tone: 'confirmed' },
  RECORD_AMENDED: { label: t("Yopilgan karta tuzatildi"), tone: 'danger' },
  RECORD_HISTORY_VIEWED: { label: t("Tibbiy karta ko'rildi"), tone: 'pending' },
  RECORD_PDF_DOWNLOADED: { label: t("Tibbiy hujjat yuklab olindi"), tone: 'pending' },
  LAB_RESULT_UPLOADED: { label: t("Tahlil yuklandi"), tone: 'confirmed' },
  LAB_RESULT_DOWNLOADED: { label: t("Tahlil yuklab olindi"), tone: 'pending' },
  LAB_RESULT_DELETED: { label: t("Tahlil o'chirildi"), tone: 'danger' },
  LAB_RESULT_RESTORED: { label: t("Tahlil qaytarildi"), tone: 'confirmed' },
  APPOINTMENT_BOOKED_BY_STAFF: { label: t("Xodim qabulga yozdi"), tone: 'muted' },
  APPOINTMENT_CANCELLED_BY_STAFF: { label: t("Xodim qabulni bekor qildi"), tone: 'muted' },
  USER_BLOCKED: { label: t("Akkaunt bloklandi"), tone: 'danger' },
  USER_UNBLOCKED: { label: t("Akkaunt blokdan chiqarildi"), tone: 'muted' },
  RECEPTIONIST_CREATED: { label: t("Registrator qo'shildi"), tone: 'muted' },
  CASHIER_CREATED: { label: t("Kassir qo'shildi"), tone: 'muted' },
  WAREHOUSE_CREATED: { label: t("Omborchi qo'shildi"), tone: 'muted' },
  DOCTOR_CREATED: { label: t("Shifokor qo'shildi"), tone: 'muted' },
  DOCTOR_UPDATED: { label: t("Shifokor tahrirlandi"), tone: 'muted' },
  DOCTOR_DEACTIVATED: { label: t("Shifokor faolsizlantirildi"), tone: 'danger' },
  SCHEDULE_CHANGED: { label: t("Ish jadvali o'zgartirildi"), tone: 'muted' },
  TIME_OFF_ADDED: { label: t("Ta'til qo'shildi"), tone: 'muted' },
  TIME_OFF_REMOVED: { label: t("Ta'til olib tashlandi"), tone: 'muted' },
  REVIEW_DELETED: { label: t("Izoh o'chirildi"), tone: 'danger' },
  INVOICE_CREATED: { label: t("Hisob ochildi"), tone: 'muted' },
  PAYMENT_RECEIVED: { label: t("To'lov qabul qilindi"), tone: 'confirmed' },
  INVOICE_CANCELLED: { label: t("Hisob bekor qilindi"), tone: 'danger' },
  ORDER_CREATED: { label: t("Buyurtma/yo'llanma berildi"), tone: 'muted' },
  ORDER_CANCELLED: { label: t("Buyurtma bekor qilindi"), tone: 'muted' },
  ORDER_COMPLETED: { label: t("Tahlil buyurtmasi bajarildi"), tone: 'confirmed' },
  FOLLOW_UP_SET: { label: t("Qayta qabul belgilandi"), tone: 'muted' },
  FOLLOW_UP_REMOVED: { label: t("Qayta qabul olib tashlandi"), tone: 'muted' },
  COMMISSION_CHANGED: { label: t("Shifokor foizi o'zgardi"), tone: 'danger' },
  LABORANT_CREATED: { label: t("Laborant qo'shildi"), tone: 'muted' },
  STOCK_ITEM_SAVED: { label: t("Ombor: mahsulot saqlandi"), tone: 'muted' },
  STOCK_RECEIVED: { label: t("Ombor: kirim"), tone: 'confirmed' },
  STOCK_DISPENSED: { label: t("Ombor: berildi"), tone: 'muted' },
  STOCK_WRITTEN_OFF: { label: t("Ombor: hisobdan chiqarildi"), tone: 'danger' },
  STOCK_ADJUSTED: { label: t("Ombor: qoldiq tuzatildi"), tone: 'danger' },
  SHIFT_OPENED: { label: t("Kassa smenasi ochildi"), tone: 'muted' },
  SHIFT_CLOSED: { label: t("Kassa smenasi yopildi"), tone: 'muted' },
  PAYMENT_REFUNDED: { label: t("Pul qaytarildi"), tone: 'danger' },
  NPS_SUBMITTED: { label: t("Bemor baho berdi"), tone: 'muted' },
  SERVICE_COMMISSION_CHANGED: { label: t("Xizmat foizi o'zgardi"), tone: 'danger' },
  CHANGE_REQUEST_APPROVED: { label: t("So'rov tasdiqlandi"), tone: 'confirmed' },
  CHANGE_REQUEST_REJECTED: { label: t("So'rov rad etildi"), tone: 'muted' },
  CERTIFICATE_ISSUED: { label: t("Ma'lumotnoma berildi"), tone: 'confirmed' },
  CERTIFICATE_REVOKED: { label: t("Ma'lumotnoma bekor qilindi"), tone: 'danger' },
  REFERRAL_CREATED: { label: t("Yo'llanma berildi"), tone: 'muted' },
  // Paketlar olib tashlangan: quyidagilar eski jurnal yozuvlari uchun
  PACKAGE_SOLD: { label: t("Paket sotildi"), tone: 'confirmed' },
  PACKAGE_USED: { label: t("Paketdan foydalanildi"), tone: 'muted' },
  PACKAGE_REFUNDED: { label: t("Paket qaytarildi"), tone: 'danger' },
  PROMO_SAVED: { label: t("Promo-kod saqlandi"), tone: 'muted' },
  PROMO_APPLIED: { label: t("Promo-kod qo'llandi"), tone: 'muted' },
  PROMO_REMOVED: { label: t("Promo-kod olib tashlandi"), tone: 'muted' },
  CRM_CONTACT: { label: t("Bemor bilan aloqa"), tone: 'muted' },
  HEALTH_PROFILE_UPDATED: { label: t("Sog'liq profili yangilandi"), tone: 'muted' },
  SERVICE_CATALOG_SAVED: { label: t("Xizmatlar katalogi o'zgardi"), tone: 'muted' },
  BACKUP_REQUESTED: { label: t("Zaxira nusxa so'raldi"), tone: 'muted' },
  LOGIN_SUCCESS: { label: t("Tizimga kirdi"), tone: 'muted' },
  LOGIN_FAILED: { label: t("Kirish urinishi muvaffaqiyatsiz"), tone: 'danger' },
  LOGOUT: { label: t("Tizimdan chiqdi"), tone: 'muted' },
  LOGOUT_ALL: { label: t("Barcha qurilmalardan chiqildi"), tone: 'pending' },
  SESSION_REVOKED: { label: t("Qurilma chiqarildi"), tone: 'pending' },
  TOKEN_REUSE_DETECTED: { label: t("Shubhali seans yopildi"), tone: 'danger' },
  PASSWORD_CHANGED: { label: t("Parol o'zgartirildi"), tone: 'pending' },
  PASSWORD_RESET_REQUESTED: { label: t("Parolni tiklash so'raldi"), tone: 'pending' },
  PASSWORD_RESET: { label: t("Parol tiklandi"), tone: 'pending' },
  EMAIL_VERIFIED: { label: t("Email tasdiqlandi"), tone: 'confirmed' },
  TWO_FACTOR_ENABLED: { label: t("2FA yoqildi"), tone: 'confirmed' },
  TWO_FACTOR_DISABLED: { label: t("2FA o'chirildi"), tone: 'danger' },
  TWO_FACTOR_RESET: { label: t("Admin 2FA'ni o'chirdi"), tone: 'danger' },
  RECOVERY_CODE_USED: { label: t("Zaxira kod ishlatildi"), tone: 'pending' },
  PERMISSIONS_CHANGED: { label: t("Ruxsatlar o'zgartirildi"), tone: 'danger' },
  TEMP_PASSWORD_ISSUED: { label: t("Vaqtinchalik parol berildi"), tone: 'danger' },
  BACKUP_DOWNLOADED: { label: t("Zaxira nusxa yuklab olindi"), tone: 'danger' },
  MAIL_SETTINGS_CHANGED: { label: t("Email sozlamasi o'zgartirildi"), tone: 'danger' },
  // Boshqa amallar: nomi so'rov yo'lidan olinadi (ROUTE_LABELS)
  ACTION_MEDICAL: { label: t("Amal"), tone: 'muted', route: true },
  ACTION_APPOINTMENTS: { label: t("Amal"), tone: 'muted', route: true },
  ACTION_MONEY: { label: t("Amal"), tone: 'muted', route: true },
  ACTION_STOCK: { label: t("Amal"), tone: 'muted', route: true },
  ACTION_STAFF: { label: t("Amal"), tone: 'muted', route: true },
  ACTION_MARKETING: { label: t("Amal"), tone: 'muted', route: true },
  ACTION_SECURITY: { label: t("Amal"), tone: 'muted', route: true },
  ACTION_OTHER: { label: t("Amal"), tone: 'muted', route: true },
}

const CATEGORIES = {
  SECURITY: t("Xavfsizlik"),
  MEDICAL: t("Tibbiy ma'lumot"),
  APPOINTMENTS: t("Qabullar"),
  MONEY: t("Pul"),
  STOCK: t("Ombor"),
  STAFF: t("Xodimlar"),
  MARKETING: t("Marketing"),
  OTHER: t("Boshqa"),
}

const ROLES = { ...ROLE_LABELS, SYSTEM: t("Tizim") }

/** Jurnal yozuvi qaysi obyektga tegishli (backend inglizcha nom yozadi). */
const ENTITIES = {
  user: t("Akkaunt"), doctor: t("Shifokor"), patient: t("Bemor"), invoice: t("Hisob"), appointment: t("Qabul"),
  order: t("Buyurtma"), certificate: t("Ma'lumotnoma"), cash_shift: t("Smena"), change_request: t("So'rov"),
  follow_up: t("Qayta qabul"), lab_result: t("Tahlil"), 'medical-summary': t("Tibbiy ko'chirma"),
  medical_record: t("Tibbiy karta"), patient_package: t("Paket"), promo: t("Promo-kod"), referral: t("Yo'llanma"),
  review: t("Izoh"), service: t("Xizmat"), service_catalog: t("Xizmat"), session: t("Seans"), stock_batch: t("Partiya"), stock_item: t("Mahsulot"),
}

const EMPTY = { category: '', action: '', actor: '', role: '', from: '', to: '' }

/** Audit jurnali: kim, qachon, qayerdan, nima qildi. Yozuvlar faqat o'qiladi. */
export default function AdminAuditPage() {
  const [filters, setFilters] = useState(EMPTY)
  const [actorInput, setActorInput] = useState('')
  const [page, setPage] = useState(0)
  const [exportError, setExportError] = useState(null)
  const [exporting, setExporting] = useState(false)
  const { data: actions } = useLoad(() => adminApi.auditActions().catch(() => []), [])
  const params = { ...filters }
  const [demo] = useReportDemo()
  const { data, error, loading } = useLoad(
    () => adminApi.audit({ ...params, page, size: 30 }),
    [filters.category, filters.action, filters.actor, filters.role, filters.from, filters.to, page, demo], `admin:audit:${demo}`,
  )

  // Ism bo'yicha qidiruv yozib bo'lingach (har harfda emas) yuboriladi
  useEffect(() => {
    const timer = setTimeout(() => {
      setFilters((f) => (f.actor === actorInput.trim() ? f : { ...f, actor: actorInput.trim() }))
      setPage(0)
    }, 350)
    return () => clearTimeout(timer)
  }, [actorInput])

  const onChange = (e) => {
    const { name, value } = e.target
    // Guruh almashsa, boshqa guruhdagi amal tanlovi bekor qilinadi
    setFilters((f) => ({ ...f, [name]: value, ...(name === 'category' ? { action: '' } : {}) }))
    setPage(0)
  }

  const reset = () => {
    setFilters(EMPTY)
    setActorInput('')
    setPage(0)
  }

  const quick = (category) => {
    setFilters({ ...EMPTY, category })
    setActorInput('')
    setPage(0)
  }

  const doExport = async () => {
    setExporting(true)
    setExportError(null)
    try {
      await adminApi.exportAudit(params)
    } catch (err) {
      setExportError(err.message)
    } finally {
      setExporting(false)
    }
  }

  const actionOptions = (actions ?? Object.keys(AUDIT_ACTIONS).map((a) => ({ action: a })))
    .filter((a) => !AUDIT_ACTIONS[a.action]?.route)
    .filter((a) => !filters.category || a.category === filters.category)
  const hasFilters = Object.values(filters).some(Boolean)

  return (
    <div className="container page">
      <div className="page-head">
        <h1>{t("Audit jurnali")}</h1>
        <div className="head-actions">
          {data && <span className="muted">{t("{0} ta yozuv", { 0: data.totalElements })}</span>}
          <button type="button" className="btn btn-ghost" disabled={exporting || !data?.totalElements} onClick={doExport}>
            {exporting ? t("Tayyorlanmoqda") : t("Excel'ga yuklab olish")}
          </button>
        </div>
      </div>
      <p className="muted measure">
        {t("Barcha amallar tarixi: kim, qachon, qayerdan (IP) va nima qilgan. Jurnalda tashxis, retsept, parol yoki xabar matni saqlanmaydi, faqat qaysi yozuvga murojaat qilingani ko'rinadi. Yozuvlarni o'zgartirib yoki o'chirib bo'lmaydi.")}
      </p>

      <WorldSwitch />

      <div className="chips audit-chips" role="group" aria-label={t("Tezkor filtr")}>
        <button type="button" className={`chip${filters.category === 'SECURITY' && !filters.action ? ' is-active' : ''}`} onClick={() => quick('SECURITY')}>
          {t("Xavfsizlik hodisalari")}
        </button>
        <button type="button" className={`chip${filters.action === 'LOGIN_FAILED' ? ' is-active' : ''}`}
          onClick={() => { setFilters({ ...EMPTY, category: 'SECURITY', action: 'LOGIN_FAILED' }); setActorInput(''); setPage(0) }}>
          {t("Muvaffaqiyatsiz kirishlar")}
        </button>
        <button type="button" className={`chip${filters.category === 'MEDICAL' && !filters.action ? ' is-active' : ''}`} onClick={() => quick('MEDICAL')}>
          {t("Tibbiy ma'lumotga murojaat")}
        </button>
        <button type="button" className={`chip${filters.category === 'MONEY' && !filters.action ? ' is-active' : ''}`} onClick={() => quick('MONEY')}>
          {t("Pul amallari")}
        </button>
      </div>

      <div className="filters">
        <Field label={t("Guruh")} name="category" as="select" value={filters.category} onChange={onChange}>
          <option value="">{t("Barchasi")}</option>
          {Object.entries(CATEGORIES).map(([key, label]) => <option key={key} value={key}>{label}</option>)}
        </Field>
        <Field label={t("Amal turi")} name="action" as="select" value={filters.action} onChange={onChange}>
          <option value="">{t("Barchasi")}</option>
          {actionOptions.map((a) => (
            <option key={a.action} value={a.action}>{AUDIT_ACTIONS[a.action]?.label ?? a.action}</option>
          ))}
        </Field>
        <Field label={t("Kim (ism yoki email)")} name="actorInput" type="search" value={actorInput}
          onChange={(e) => setActorInput(e.target.value)} />
        <Field label={t("Rol")} name="role" as="select" value={filters.role} onChange={onChange}>
          <option value="">{t("Barchasi")}</option>
          {Object.entries(ROLES).map(([key, label]) => <option key={key} value={key}>{label}</option>)}
        </Field>
        <Field label={t("Dan")} name="from" type="date" value={filters.from} onChange={onChange} />
        <Field label={t("Gacha")} name="to" type="date" value={filters.to} onChange={onChange} />
        {hasFilters && (
          <button type="button" className="btn btn-ghost filters-reset" onClick={reset}>{t("Filtrni tozalash")}</button>
        )}
      </div>

      <Alert onClose={() => setExportError(null)}>{exportError}</Alert>
      <Alert>{error?.message}</Alert>
      {loading && !data ? (
        <Loading />
      ) : data?.content.length === 0 ? (
        <EmptyState title={t("Jurnalda yozuvlar yo'q")}>{hasFilters && t("Filtrni o'zgartirib ko'ring.")}</EmptyState>
      ) : (
        <div className={`table-wrap${loading ? ' is-refreshing' : ''}`}>
          <table className="table">
            <thead>
              <tr>
                <th>{t("Vaqt")}</th>
                <th>{t("Kim")}</th>
                <th>{t("Amal")}</th>
                <th>{t("Tafsilot")}</th>
                <th>IP</th>
              </tr>
            </thead>
            <tbody>
              {data?.content.map((e) => {
                const a = AUDIT_ACTIONS[e.action] ?? { label: e.action, tone: 'muted' }
                const label = a.route ? (ROUTE_LABELS[e.details] ?? e.details) : a.label
                return (
                  <tr key={e.id}>
                    <td>
                      <strong>{formatTime(e.createdAt)}</strong>
                      <div className="muted small">{formatDayMonth(e.createdAt)}</div>
                    </td>
                    <td>
                      {e.actorName === 'guest' ? t("Mehmon") : (e.actorFullName ?? e.actorName)}
                      <div className="muted small">
                        {e.actorName === 'guest' ? t("tizimga kirmagan") : (ROLES[e.actorRole] ?? t("Tizim"))}
                        {e.actorFullName && ` · ${e.actorName}`}
                      </div>
                    </td>
                    <td>
                      <span className={`badge badge-${a.tone}`}>{label}</span>
                    </td>
                    <td className="muted">
                      {e.entityType
                        ? `${ENTITIES[e.entityType] ?? e.entityType}${e.entityId != null ? ` #${e.entityId}` : ''}`
                        : e.entityId != null && `#${e.entityId}`}
                      {e.details && !a.route && <div className="small audit-details">{t(e.details)}</div>}
                    </td>
                    <td className="muted small nowrap">{e.ip ?? '—'}</td>
                  </tr>
                )
              })}
            </tbody>
          </table>
        </div>
      )}
      {data && <Pagination page={data.page} totalPages={data.totalPages} onChange={setPage} />}
    </div>
  )
}
