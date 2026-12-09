import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { staffApi } from '../../api/endpoints.js'
import Alert from '../../components/Alert.jsx'
import Loading from '../../components/Loading.jsx'
import { t } from '../../i18n/index.js'

/** Bemorlar: barcha xodimlar bemorni topib, uning tibbiy kartasini ochadi. */
export default function PatientsPage() {
  const [q, setQ] = useState('')
  const [results, setResults] = useState(null)
  const [error, setError] = useState(null)
  const [loading, setLoading] = useState(false)

  // Yozishdan to'xtagach 300 ms o'tib qidiramiz
  useEffect(() => {
    const query = q.trim()
    if (query.length < 2) {
      setResults(null)
      return undefined
    }
    let cancelled = false
    const timer = setTimeout(() => {
      setLoading(true)
      setError(null)
      staffApi.searchPatients(query)
        .then((list) => !cancelled && setResults(list))
        .catch((err) => !cancelled && setError(err.message))
        .finally(() => !cancelled && setLoading(false))
    }, 300)
    return () => {
      cancelled = true
      clearTimeout(timer)
    }
  }, [q])

  return (
    <div className="container page">
      <div className="page-head">
        <h1>{t("Bemorlar")}</h1>
      </div>
      <p className="muted measure">
        {t("Bemorni toping va tibbiy kartasini oching: xulosalar, retseptlar, tahlillar, qabullar va oila a'zolari. Har bir ochilish jurnalga yoziladi.")}
      </p>
      <div className="field patient-search">
        <label htmlFor="patient-q">{t("Ism, telefon yoki email")}</label>
        <input id="patient-q" type="search" autoFocus value={q} onChange={(e) => setQ(e.target.value)}
          placeholder={t("Kamida 2 ta harf")} />
      </div>
      <Alert>{error}</Alert>
      {loading && !results ? <Loading /> : results && (
        results.length === 0 ? (
          <p className="muted">{t("Hech narsa topilmadi")}</p>
        ) : (
          <ul className="member-list">
            {results.map((p) => (
              <li key={p.id}>
                <div>
                  <strong>{p.fullName}</strong>
                  <span className="muted small">{[p.phone, p.email?.endsWith('@baxamed.local') ? null : p.email].filter(Boolean).join(' · ')}</span>
                </div>
                <Link className="btn btn-ghost btn-sm" to={`/patients/${p.id}`}>{t("Kartani ochish")}</Link>
              </li>
            ))}
          </ul>
        )
      )}
    </div>
  )
}
