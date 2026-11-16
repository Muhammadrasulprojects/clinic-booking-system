import { useState } from 'react'
import { Link } from 'react-router-dom'
import { adminApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import StatusBadge from '../../components/StatusBadge.jsx'
import Pagination from '../../components/Pagination.jsx'
import Loading from '../../components/Loading.jsx'
import Alert from '../../components/Alert.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import Field from '../../components/Field.jsx'
import { STATUS, formatLongDate, formatTime } from '../../utils/format.js'

export default function AdminAppointmentsPage() {
  const [filters, setFilters] = useState({ date: '', doctorId: '', status: '' })
  const [page, setPage] = useState(0)
  const { data: doctors } = useLoad(() => adminApi.doctors({ size: 100 }), [])
  const { data, error, loading } = useLoad(
    () => adminApi.appointments({ ...filters, page, size: 20 }),
    [filters.date, filters.doctorId, filters.status, page],
  )

  const onChange = (e) => {
    setFilters({ ...filters, [e.target.name]: e.target.value })
    setPage(0)
  }
  const hasFilters = filters.date || filters.doctorId || filters.status

  return (
    <div className="container page">
      <div className="page-head">
        <h1>Barcha qabullar</h1>
        <div className="head-actions">
          {data && <p className="muted">{data.totalElements} ta yozuv</p>}
          <Link to="/reception" className="btn btn-ghost">
            Registratura
          </Link>
        </div>
      </div>

      <div className="filters">
        <Field label="Sana" name="date" type="date" value={filters.date} onChange={onChange} />
        <Field label="Shifokor" name="doctorId" as="select" value={filters.doctorId} onChange={onChange}>
          <option value="">Barchasi</option>
          {(doctors?.content ?? []).map((d) => (
            <option key={d.id} value={d.id}>
              {d.fullName}
            </option>
          ))}
        </Field>
        <Field label="Holat" name="status" as="select" value={filters.status} onChange={onChange}>
          <option value="">Barchasi</option>
          {Object.entries(STATUS).map(([key, s]) => (
            <option key={key} value={key}>
              {s.label}
            </option>
          ))}
        </Field>
        {hasFilters && (
          <button type="button" className="btn btn-ghost filters-reset"
            onClick={() => { setFilters({ date: '', doctorId: '', status: '' }); setPage(0) }}>
            Filtrlarni tozalash
          </button>
        )}
      </div>

      <Alert>{error?.message}</Alert>
      {loading && !data ? (
        <Loading />
      ) : data?.content.length === 0 ? (
        <EmptyState title="Tanlangan filtrlar bo'yicha qabullar topilmadi" />
      ) : (
        <div className={`table-wrap${loading ? ' is-refreshing' : ''}`}>
          <table className="table">
            <thead>
              <tr>
                <th>Sana va vaqt</th>
                <th>Bemor</th>
                <th>Shifokor</th>
                <th>Holat</th>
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
                    <div className="muted small">{a.patientPhone ?? 'Telefon yo\'q'}</div>
                  </td>
                  <td>
                    {a.doctorName}
                    <div className="muted small">{a.specialtyName}</div>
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
