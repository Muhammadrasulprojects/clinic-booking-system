import Field from './Field.jsx'
import { addDays, monthStart, toISODate } from '../utils/format.js'
import { t } from '../i18n/index.js'

/** Davr tanlash: sanadan sanagacha va tez tugmalar. onChange(from, to). */
export default function PeriodFilter({ from, to, onChange }) {
  const today = toISODate(new Date())
  const quick = [
    { label: t("Shu oy"), from: monthStart(), to: today },
    { label: t("Oxirgi 7 kun"), from: toISODate(addDays(new Date(), -6)), to: today },
    { label: t("Oxirgi 30 kun"), from: toISODate(addDays(new Date(), -29)), to: today },
  ]
  return (
    <div className="filters">
      <Field label={t("Boshlanishi")} name="from" type="date" value={from} max={to}
        onChange={(e) => e.target.value && onChange(e.target.value, to)} />
      <Field label={t("Tugashi")} name="to" type="date" value={to} min={from}
        onChange={(e) => e.target.value && onChange(from, e.target.value)} />
      <div className="quick-periods">
        {quick.map((q) => (
          <button key={q.label} type="button" className="btn btn-ghost btn-sm" onClick={() => onChange(q.from, q.to)}>
            {q.label}
          </button>
        ))}
      </div>
    </div>
  )
}
