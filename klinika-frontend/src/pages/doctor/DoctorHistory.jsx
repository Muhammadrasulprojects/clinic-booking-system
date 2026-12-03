import { useEffect, useState } from 'react'
import { doctorPanelApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import { useLive } from '../../hooks/useLive.js'
import StatusBadge from '../../components/StatusBadge.jsx'
import Loading from '../../components/Loading.jsx'
import Alert from '../../components/Alert.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import Field from '../../components/Field.jsx'
import Pagination from '../../components/Pagination.jsx'
import { STATUS, formatDayMonth, formatTime } from '../../utils/format.js'
import { t, td } from '../../i18n/index.js'

const EMPTY = { status: '', q: '', from: '', to: '' }

/**
 * Shifokorning barcha qabullari: o'tgan, tugagan, bekor qilingan, kelmagan va kelgusi.
 * Yangilari birinchi; holat, bemor ismi va sana bo'yicha filtr.
 */
export default function DoctorHistory({ onRecord, onPatient, onDocs }) {
  const [filters, setFilters] = useState(EMPTY)
  const [search, setSearch] = useState('')
  const [page, setPage] = useState(0)
  const { data, error, loading, reload } = useLoad(
    () => doctorPanelApi.history({ ...filters, page, size: 20 }),
    [filters.status, filters.q, filters.from, filters.to, page], 'doc:history',
  )
  useLive('appointments', reload)

  // Ism yozib bo'lingach qidiriladi (har harfda emas)
  useEffect(() => {
    const timer = setTimeout(() => {
      setFilters((f) => (f.q === search.trim() ? f : { ...f, q: search.trim() }))
      setPage(0)
    }, 350)
    return () => clearTimeout(timer)
  }, [search])

  const onChange = (e) => {
    setFilters({ ...filters, [e.target.name]: e.target.value })
    setPage(0)
  }
  const hasFilters = Object.values(filters).some(Boolean)

  return (
    <div className="stack">
      <div className="filters">
        <Field label={t("Bemor ismi")} name="search" type="search" value={search} onChange={(e) => setSearch(e.target.value)} />
        <Field label={t("Holat")} name="status" as="select" value={filters.status} onChange={onChange}>
          <option value="">{t("Barchasi")}</option>
          {Object.entries(STATUS).map(([key, s]) => <option key={key} value={key}>{s.label}</option>)}
        </Field>
        <Field label={t("Dan")} name="from" type="date" value={filters.from} onChange={onChange} />
        <Field label={t("Gacha")} name="to" type="date" value={filters.to} onChange={onChange} />
        {hasFilters && (
          <button type="button" className="btn btn-ghost filters-reset"
            onClick={() => { setFilters(EMPTY); setSearch(''); setPage(0) }}>
            {t("Filtrni tozalash")}
          </button>
        )}
      </div>

      <Alert>{error?.message}</Alert>
      {data && <p className="muted small">{t("{0} ta qabul", { 0: data.totalElements })}</p>}
      {loading && !data ? (
        <Loading />
      ) : data?.content.length === 0 ? (
        <EmptyState title={t("Qabullar topilmadi")}>{hasFilters && t("Filtrni o'zgartirib ko'ring.")}</EmptyState>
      ) : (
        <div className={`table-wrap${loading ? ' is-refreshing' : ''}`}>
          <table className="table">
            <thead>
              <tr>
                <th>{t("Sana")}</th>
                <th>{t("Bemor")}</th>
                <th>{t("Xizmat")}</th>
                <th>{t("Holat")}</th>
                <th><span className="visually-hidden">{t("Amallar")}</span></th>
              </tr>
            </thead>
            <tbody>
              {data?.content.map((a) => (
                <tr key={a.id}>
                  <td className="nowrap">
                    <strong>{formatDayMonth(a.startAt)}</strong>
                    <div className="muted small">{formatTime(a.startAt)}, {a.startAt.slice(0, 4)}</div>
                  </td>
                  <td>
                    <button type="button" className="link-btn" onClick={() => onPatient(a)} title={t("Bemorning qabullar tarixi")}>
                      {a.patientName}
                    </button>
                    {a.patientPhone && <div className="muted small">{a.patientPhone}</div>}
                  </td>
                  <td className="muted">{td(a.serviceName) ?? '—'}</td>
                  <td><StatusBadge status={a.status} /></td>
                  <td className="table-actions">
                    {(a.status === 'COMPLETED' || a.hasRecord) && (
                      <button type="button" className="btn btn-ghost btn-sm" onClick={() => onRecord(a)}>
                        {a.hasRecord ? t("Tibbiy karta") : t("Kartani to'ldirish")}
                      </button>
                    )}
                    {a.status === 'COMPLETED' && (
                      <button type="button" className="btn btn-ghost btn-sm" onClick={() => onDocs(a)}>
                        {t("Hujjatlar")}
                      </button>
                    )}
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
