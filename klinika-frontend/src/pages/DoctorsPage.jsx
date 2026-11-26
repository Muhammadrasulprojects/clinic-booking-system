import { plural, t } from '../i18n/index.js'
import { experience } from '../utils/format.js'
import { useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { doctorApi, specialtyApi } from '../api/endpoints.js'
import { useLoad } from '../hooks/useLoad.js'
import Avatar from '../components/Avatar.jsx'
import { RatingLine } from '../components/Stars.jsx'
import Pagination from '../components/Pagination.jsx'
import Loading from '../components/Loading.jsx'
import Alert from '../components/Alert.jsx'
import EmptyState from '../components/EmptyState.jsx'

export default function DoctorsPage() {
  const [params, setParams] = useSearchParams()
  const specialtyId = params.get('specialtyId') ?? ''
  const q = params.get('q') ?? ''
  const page = Number(params.get('page') ?? 0)

  const [search, setSearch] = useState(q)
  const { data: specialties } = useLoad(() => specialtyApi.list(), [], 'specialties')
  const { data, error, loading } = useLoad(
    () => doctorApi.list({ specialtyId, q, page, size: 12 }),
    [specialtyId, q, page], 'doctors',
  )

  // Filtrlar URL'da saqlanadi: sahifani yangilasa yoki havolani ulashsa ham saqlanib qoladi
  const update = (changes) => {
    const next = new URLSearchParams(params)
    Object.entries(changes).forEach(([k, v]) => (v === '' || v === null ? next.delete(k) : next.set(k, v)))
    if (!('page' in changes)) next.delete('page')
    setParams(next, { replace: true })
  }

  // Har bir harfda so'rov yubormaslik uchun 300 ms kutamiz
  useEffect(() => {
    if (search === q) return
    const timer = setTimeout(() => update({ q: search.trim() }), 300)
    return () => clearTimeout(timer)
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [search])

  const activeSpecialty = specialties?.find((s) => String(s.id) === specialtyId)

  return (
    <div className="container page">
      <div className="page-head">
        <h1>{activeSpecialty ? activeSpecialty.name : t('Shifokorlar')}</h1>
        {data && <p className="muted">{plural(data.totalElements, 'ta shifokor', ['врач', 'врача', 'врачей'], ['doctor', 'doctors'])}</p>}
      </div>

      <div className="filters">
        <div className="field">
          <label htmlFor="search">{t("Ism bo'yicha qidirish")}</label>
          <input id="search" type="search" placeholder={t('Masalan, Karimov')} value={search} onChange={(e) => setSearch(e.target.value)} />
        </div>
        <div className="field">
          <label htmlFor="specialty">{t('Mutaxassislik')}</label>
          <select id="specialty" value={specialtyId} onChange={(e) => update({ specialtyId: e.target.value })}>
            <option value="">{t('Barchasi')}</option>
            {(specialties ?? []).map((s) => (
              <option key={s.id} value={s.id}>
                {t(s.name)}
              </option>
            ))}
          </select>
        </div>
      </div>

      <Alert>{error?.message}</Alert>
      {loading && !data ? (
        <Loading />
      ) : data?.content.length === 0 ? (
        <EmptyState title={t('Bu shartlarga mos shifokor topilmadi')}>
          {t('Boshqa mutaxassislikni tanlang yoki qidiruvdagi ismni tekshiring.')}
        </EmptyState>
      ) : (
        <ul className={`doctor-grid${loading ? ' is-refreshing' : ''}`}>
          {data?.content.map((d) => (
            <li key={d.id}>
              <Link to={`/doctors/${d.id}`} className="doctor-card">
                <Avatar name={d.fullName} src={d.photoUrl} size="lg" />
                <div>
                  <h2 className="doctor-card-name">{d.fullName}</h2>
                  <p className="doctor-card-spec">{t(d.specialty.name)}</p>
                  <p className="muted small">{experience(d.experienceYears)}</p>
                  <RatingLine average={d.averageRating} count={d.reviewCount} />
                </div>
              </Link>
            </li>
          ))}
        </ul>
      )}

      {data && <Pagination page={data.page} totalPages={data.totalPages} onChange={(p) => update({ page: p })} />}
    </div>
  )
}
