import { useState } from 'react'
import { adminApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Pagination from '../../components/Pagination.jsx'
import Loading from '../../components/Loading.jsx'
import Alert from '../../components/Alert.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import Field from '../../components/Field.jsx'
import { formatDayMonth, formatTime } from '../../utils/format.js'

// Backenddagi AuditAction bilan bir xil. tone: tibbiy ma'lumotga tegishli amallar ajratib ko'rsatiladi.
const ACTIONS = {
  RECORD_CREATED: { label: "Tibbiy karta to'ldirildi", tone: 'confirmed' },
  RECORD_UPDATED: { label: 'Tibbiy karta tahrirlandi', tone: 'confirmed' },
  RECORD_AMENDED: { label: 'Yopilgan karta tuzatildi', tone: 'danger' },
  RECORD_HISTORY_VIEWED: { label: "Tibbiy tarix ko'rildi", tone: 'pending' },
  RECORD_PDF_DOWNLOADED: { label: 'Retsept PDF yuklab olindi', tone: 'pending' },
  LAB_RESULT_UPLOADED: { label: 'Tahlil yuklandi', tone: 'confirmed' },
  LAB_RESULT_DOWNLOADED: { label: 'Tahlil yuklab olindi', tone: 'pending' },
  LAB_RESULT_DELETED: { label: "Tahlil o'chirildi", tone: 'danger' },
  APPOINTMENT_BOOKED_BY_STAFF: { label: 'Xodim qabulga yozdi', tone: 'muted' },
  APPOINTMENT_CANCELLED_BY_STAFF: { label: 'Xodim qabulni bekor qildi', tone: 'muted' },
  USER_BLOCKED: { label: 'Akkaunt bloklandi', tone: 'danger' },
  USER_UNBLOCKED: { label: 'Akkaunt blokdan chiqarildi', tone: 'muted' },
  RECEPTIONIST_CREATED: { label: "Registrator qo'shildi", tone: 'muted' },
  DOCTOR_CREATED: { label: "Shifokor qo'shildi", tone: 'muted' },
  DOCTOR_UPDATED: { label: 'Shifokor tahrirlandi', tone: 'muted' },
  DOCTOR_DEACTIVATED: { label: 'Shifokor faolsizlantirildi', tone: 'danger' },
  SCHEDULE_CHANGED: { label: "Ish jadvali o'zgartirildi", tone: 'muted' },
  TIME_OFF_ADDED: { label: "Ta'til qo'shildi", tone: 'muted' },
  TIME_OFF_REMOVED: { label: "Ta'til olib tashlandi", tone: 'muted' },
  REVIEW_DELETED: { label: "Izoh o'chirildi", tone: 'danger' },
  INVOICE_CREATED: { label: 'Hisob ochildi', tone: 'muted' },
  PAYMENT_RECEIVED: { label: "To'lov qabul qilindi", tone: 'confirmed' },
  INVOICE_CANCELLED: { label: 'Hisob bekor qilindi', tone: 'danger' },
  ORDER_CREATED: { label: "Buyurtma/yo'llanma berildi", tone: 'muted' },
  ORDER_CANCELLED: { label: 'Buyurtma bekor qilindi', tone: 'muted' },
  ORDER_COMPLETED: { label: 'Tahlil buyurtmasi bajarildi', tone: 'confirmed' },
  FOLLOW_UP_SET: { label: 'Qayta qabul belgilandi', tone: 'muted' },
  FOLLOW_UP_REMOVED: { label: 'Qayta qabul olib tashlandi', tone: 'muted' },
  COMMISSION_CHANGED: { label: "Shifokor foizi o'zgardi", tone: 'danger' },
  LABORANT_CREATED: { label: "Laborant qo'shildi", tone: 'muted' },
}

const ROLES = { ADMIN: 'Admin', DOCTOR: 'Shifokor', RECEPTIONIST: 'Registrator', LABORANT: 'Laborant', PATIENT: 'Bemor' }

/** Audit jurnali: kim, qachon, nima qildi. Yozuvlar faqat o'qiladi. */
export default function AdminAuditPage() {
  const [action, setAction] = useState('')
  const [page, setPage] = useState(0)
  const { data, error, loading } = useLoad(() => adminApi.audit({ action, page, size: 30 }), [action, page])

  return (
    <div className="container page">
      <div className="page-head">
        <h1>Audit jurnali</h1>
        {data && <p className="muted">{data.totalElements} ta yozuv</p>}
      </div>
      <p className="muted measure">
        Muhim amallar tarixi: kim, qachon, nima qilgan. Jurnalda tashxis yoki retsept matni saqlanmaydi, faqat qaysi
        yozuvga murojaat qilingani ko'rinadi. Yozuvlarni o'zgartirib yoki o'chirib bo'lmaydi.
      </p>

      <div className="filters">
        <Field label="Amal turi" name="action" as="select" value={action}
          onChange={(e) => { setAction(e.target.value); setPage(0) }}>
          <option value="">Barchasi</option>
          {Object.entries(ACTIONS).map(([key, a]) => (
            <option key={key} value={key}>{a.label}</option>
          ))}
        </Field>
      </div>

      <Alert>{error?.message}</Alert>
      {loading && !data ? (
        <Loading />
      ) : data?.content.length === 0 ? (
        <EmptyState title="Jurnalda yozuvlar yo'q" />
      ) : (
        <div className={`table-wrap${loading ? ' is-refreshing' : ''}`}>
          <table className="table">
            <thead>
              <tr>
                <th>Vaqt</th>
                <th>Kim</th>
                <th>Amal</th>
                <th>Tafsilot</th>
              </tr>
            </thead>
            <tbody>
              {data?.content.map((e) => {
                const a = ACTIONS[e.action] ?? { label: e.action, tone: 'muted' }
                return (
                  <tr key={e.id}>
                    <td>
                      <strong>{formatTime(e.createdAt)}</strong>
                      <div className="muted small">{formatDayMonth(e.createdAt)}</div>
                    </td>
                    <td>
                      {e.actorName}
                      <div className="muted small">{ROLES[e.actorRole] ?? 'Tizim'}</div>
                    </td>
                    <td>
                      <span className={`badge badge-${a.tone}`}>{a.label}</span>
                    </td>
                    <td className="muted">
                      {e.entityType && `${e.entityType} #${e.entityId}`}
                      {e.details && <div className="small">{e.details}</div>}
                    </td>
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
