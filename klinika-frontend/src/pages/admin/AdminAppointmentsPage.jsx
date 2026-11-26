import { useState } from 'react'
import { Link } from 'react-router-dom'
import { adminApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import { useLive } from '../../hooks/useLive.js'
import StatusBadge from '../../components/StatusBadge.jsx'
import Pagination from '../../components/Pagination.jsx'
import Loading from '../../components/Loading.jsx'
import Alert from '../../components/Alert.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import Field from '../../components/Field.jsx'
import { STATUS, formatLongDate, formatTime } from '../../utils/format.js'
import { t } from '../../i18n/index.js'

export default function AdminAppointmentsPage() {
  const [filters, setFilters] = useState({ date: '', doctorId: '', status: '' })
  const [page, setPage] = useState(0)
  const { data: doctors } = useLoad(() => adminApi.doctors({ size: 100 }), [], 'admin:doctors100')
  const { data, error, loading, reload } = useLoad(
    () => adminApi.appointments({ ...filters, page, size: 20 }),
    [filters.date, filters.doctorId, filters.status, page], 'admin:appointments',
  )
  useLive('appointments', reload)

  const onChange = (e) => {
    setFilters({ ...filters, [e.target.name]: e.target.value })
    setPage(0)
  }
  const hasFilters = filters.date || filters.doctorId || filters.status

  return (
    <div className="container page">
      <div className="page-head">
        <h1>{t("Barcha qabullar")}</h1>
        <div className="head-actions">
          {data && <p className="muted">{t("{0} ta yozuv", { 0: data.totalElements })}</p>}
          <Link to="/reception" className="btn btn-ghost">
            {t("Registratura")}
          </Link>
        </div>
      </div>

      <div className="filters">
        <Field label={t("Sana")} name="date" type="date" value={filters.date} onChange={onChange} />
        <Field label={t("Shifokor")} name="doctorId" as="select" value={filters.doctorId} onChange={onChange}>
          <option value="">{t("Barchasi")}</option>
          {(doctors?.content ?? []).map((d) => (
            <option key={d.id} value={d.id}>
              {d.fullName}
            </option>
          ))}
        </Field>
        <Field label={t("Holat")} name="status" as="select" value={filters.status} onChange={onChange}>
          <option value="">{t("Barchasi")}</option>
          {Object.entries(STATUS).map(([key, s]) => (
            <option key={key} value={key}>
              {s.label}
            </option>
          ))}
        </Field>
        {hasFilters && (
          <button type="button" className="btn btn-ghost filters-reset"
            onClick={() => { setFilters({ date: '', doctorId: '', status: '' }); setPage(0) }}>
            {t("Filtrlarni tozalash")}
          </button>
        )}
      </div>

      <Alert>{error?.message}</Alert>
      {loading && !data ? (
        <Loading />
      ) : data?.content.length === 0 ? (
        <EmptyState title={t("Tanlangan filtrlar bo'yicha qabullar topilmadi")} />
      ) : (
        <div className={`table-wrap${loading ? ' is-refreshing' : ''}`}>
          <table className="table">
            <thead>
              <tr>
                <th>{t("Sana va vaqt")}</th>
                <th>{t("Bemor")}</th>
                <th>{t("Shifokor")}</th>
                <th>{t("Holat")}</th>
              </tr>
            </thead>
            <tbody>
              {data?.content.map((a) => (
                <tr key={a.id}>
                  <td>
                    <strong>{formatTime(a.startAt)}</strong>
                    <div className="muted small">{formatLongDate(a.startAt)}</div>
                  </td>
                  <td>
                    {a.patientName}
                    <div className="muted small">{a.patientPhone ?? t("Telefon yo'q")}</div>
                  </td>
                  <td>
                    {a.doctorName}
                    <div className="muted small">{t(a.specialtyName)}</div>
                  </td>
                  <td>
                    <StatusBadge status={a.status} />
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {data && <Pagination page={data.page} totalPages={data.totalPages} onChange={setPage} />}
    </div>
  )
}
