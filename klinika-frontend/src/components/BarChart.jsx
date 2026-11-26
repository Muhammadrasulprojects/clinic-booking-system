import { formatDayMonth, formatSum } from '../utils/format.js'
import { t } from '../i18n/index.js'

/** Kunlik tushum grafigi: kutubxonasiz, faqat CSS. rows: [{ date, amount }]. */
export default function BarChart({ rows }) {
  const max = Math.max(1, ...rows.map((r) => Number(r.amount)))
  const total = rows.reduce((s, r) => s + Number(r.amount), 0)
  if (total === 0) return <p className="muted">{t("Bu davrda to'lovlar yo'q.")}</p>
  const labelEvery = Math.ceil(rows.length / 8)

  return (
    <div className="chart">
      <div className="chart-max muted small">{formatSum(max)}</div>
      <div className="chart-bars" role="img" aria-label={t("Kunlik tushum, eng ko'pi {0}", { 0: formatSum(max) })}>
        {rows.map((r) => (
          <div key={r.date} className="chart-col" title={`${formatDayMonth(r.date)}: ${formatSum(r.amount)}`}>
            <div className="chart-bar" style={{ height: `${(Number(r.amount) / max) * 100}%` }} />
          </div>
        ))}
      </div>
      <div className="chart-axis">
        {rows.map((r, i) => (
          <span key={r.date}>{i % labelEvery === 0 ? formatDayMonth(r.date).split('-')[0] : ''}</span>
        ))}
      </div>
    </div>
  )
}
