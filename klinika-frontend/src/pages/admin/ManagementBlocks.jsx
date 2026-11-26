import { Fragment, useMemo, useState } from 'react'
import { PAYMENT_METHODS, formatSum } from '../../utils/format.js'
import { t } from '../../i18n/index.js'

/** Rahbar hisoboti bloklari: KPI kartalari, oylik grafik, pul oqimi, marketing, shifokorlar jadvali, band soatlar. */

const MONTHS = [t("Yan"), t("Fev"), t("Mar"), t("Apr"), t("May"), t("Iyun"), t("Iyul"), t("Avg"), t("Sen"), t("Okt"), t("Noy"), t("Dek")]

const WEEKDAYS = [t("Du"), t("Se"), t("Cho"), t("Pa"), t("Ju"), t("Sha"), t("Ya")]

const fmtNumber = (v) => new Intl.NumberFormat('ru-RU').format(Number(v)).replace(/[\u00a0\u202f]/g, ' ')

function kpiValue(k) {
  if (k.value == null) return '—'
  if (k.unit === "so'm") return formatSum(k.value)
  if (k.unit === '%') return `${Number(k.value).toFixed(1)}%`
  if (k.unit === '/ 5') return `${Number(k.value).toFixed(2)} / 5`
  return `${fmtNumber(k.value)} ${t(k.unit)}`.trim()
}

export function KpiCard({ k }) {
  const change = k.changePercent
  const good = change == null || change === 0 ? null : (change > 0) === k.goodWhenUp
  return (
    <div className="mgmt-kpi">
      <dt>{k.label}</dt>
      <dd>
        <span className="mgmt-kpi-value">{kpiValue(k)}</span>
        {change != null && (
          <span className={`delta ${good ? 'delta-good' : good === false ? 'delta-bad' : ''}`}
            title={t("O'tgan davr: {0}", { 0: kpiValue({ ...k, value: k.previous }) })}>
            {change > 0 ? '▲' : change < 0 ? '▼' : '•'} {Math.abs(change)}%
          </span>
        )}
        {change == null && k.previous == null && k.key === 'debt' && <span className="muted small">{t("hozirgi holat")}</span>}
        {change == null && k.previous != null && <span className="muted small">{t("o'tgan davrda yo'q edi")}</span>}
      </dd>
    </div>
  )
}

export function MonthChart({ months }) {
  const max = Math.max(1, ...months.map((m) => Number(m.revenue)))
  const total = months.reduce((s, m) => s + Number(m.revenue), 0)
  if (total === 0) return <p className="muted">{t("Hali to'lovlar yo'q.")}</p>
  return (
    <div className="month-chart" role="img" aria-label={t("Oylar bo'yicha kassa tushumi")}>
      {months.map((m) => {
        const d = new Date(m.month)
        return (
          <div key={m.month} className="month-col"
            title={t("{0} {1}: {2}, {3} qabul, {4} yangi bemor", { 0: MONTHS[d.getMonth()], 1: d.getFullYear(), 2: formatSum(m.revenue), 3: m.visits, 4: m.newPatients })}>
            <div className="month-bar-wrap"><div className="month-bar" style={{ height: `${(Number(m.revenue) / max) * 100}%` }} /></div>
            <span className="month-label">{MONTHS[d.getMonth()]}</span>
            <span className="month-sub">{m.visits}</span>
          </div>
        )
      })}
      <p className="muted small month-legend">{t("Ustun: kassa tushumi. Pastdagi raqam: o'tkazilgan qabullar. Ustunga sichqoncha olib boring: batafsil.")}</p>
    </div>
  )
}

export function MoneyBlock({ money }) {
  return (
    <section className="panel" aria-labelledby="money-title">
      <h2 id="money-title" className="h3">{t("Pul qayerdan keldi")}</h2>
      <dl className="dl-grid">
        {Object.entries(money.byMethod).map(([k, v]) => (
          <Fragment key={k}><dt>{PAYMENT_METHODS[k] ?? k}</dt><dd>{formatSum(v)}</dd></Fragment>
        ))}
        <dt><strong>{t("Jami kassa")}</strong></dt><dd><strong>{formatSum(money.cashIn)}</strong></dd>
        <dt>{t("Shundan paket sotuvi")}</dt><dd>{formatSum(money.packageSales)}</dd>
        <dt>{t("Paket hisobidan xizmatlar")}</dt><dd>{formatSum(money.paidFromPackages)}</dd>
        <dt>{t("Qaytarilgan")}</dt><dd>{formatSum(money.refunds)}</dd>
        <dt>{t("Hisoblangan xizmatlar")}</dt><dd>{formatSum(money.billed)}</dd>
        <dt>{t("Chegirmalar")}</dt><dd>{t("{0} (promo: {1})", { 0: formatSum(money.discounts), 1: formatSum(money.promoDiscounts) })}</dd>
        <dt>{t("Bemorlar qarzi")}</dt><dd>{formatSum(money.outstandingDebt)}</dd>
      </dl>
    </section>
  )
}

export function MarketingBlock({ m }) {
  return (
    <section className="panel" aria-labelledby="mkt-title">
      <h2 id="mkt-title" className="h3">{t("Paketlar, promo-kodlar, takliflar")}</h2>
      <dl className="dl-grid">
        <dt>{t("Sotilgan paketlar")}</dt><dd>{t("{0} ta, {1}", { 0: m.packagesSold, 1: formatSum(m.packagesAmount) })}</dd>
        <dt>{t("Paketdan ishlatilgan xizmatlar")}</dt><dd>{m.packageServicesUsed}</dd>
        <dt>{t("Promo-kod ishlatildi")}</dt><dd>{t("{0} marta, chegirma {1}", { 0: m.promoUses, 1: formatSum(m.promoDiscount) })}</dd>
        <dt>{t("Do'st taklifi bilan kelganlar")}</dt><dd>{t("{0} ro'yxatdan o'tdi, {1} to'ladi", { 0: m.invitedRegistered, 1: m.invitedPaid })}</dd>
      </dl>
      {m.topPromos.length > 0 && (
        <div className="table-wrap">
          <table className="table table-compact">
            <thead><tr><th>{t("Kod")}</th><th>{t("Ishlatildi")}</th><th>{t("Chegirma")}</th><th>{t("Hisob (chegirmadan keyin)")}</th></tr></thead>
            <tbody>
              {m.topPromos.map((p) => (
                <tr key={p.code}><td><strong>{p.code}</strong></td><td>{p.uses}</td><td>{formatSum(p.discount)}</td><td>{formatSum(p.billed)}</td></tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  )
}

const DOCTOR_COLUMNS = [
  { key: 'name', label: t("Shifokor") },
  { key: 'completed', label: t("O'tkazildi"), num: true },
  { key: 'revenue', label: t("Tushum"), num: true, money: true },
  { key: 'averageCheck', label: t("O'rtacha chek"), num: true, money: true },
  { key: 'noShowPercent', label: t("Kelmagan"), num: true, pct: true },
  { key: 'returningPercent', label: t("Qaytgan"), num: true, pct: true },
  { key: 'rating', label: t("Baho"), num: true },
]

export function DoctorsTable({ rows }) {
  const [sort, setSort] = useState({ key: 'revenue', dir: -1 })
  const sorted = useMemo(() => [...rows].sort((a, b) => {
    const x = a[sort.key] ?? -1
    const y = b[sort.key] ?? -1
    return (typeof x === 'string' ? x.localeCompare(y) : Number(x) - Number(y)) * sort.dir
  }), [rows, sort])
  const toggle = (key) => setSort((s) => (s.key === key ? { key, dir: -s.dir } : { key, dir: key === 'name' ? 1 : -1 }))

  return (
    <section className="panel" aria-labelledby="doc-title">
      <h2 id="doc-title" className="h3">{t("Shifokorlar")}</h2>
      <p className="muted small">{t("Ustun nomini bosib saralang. \"Qaytgan\": shu shifokorga avval ham kelgan bemorlar ulushi.")}</p>
      <div className="table-wrap">
        <table className="table table-compact">
          <thead>
            <tr>
              {DOCTOR_COLUMNS.map((c) => (
                <th key={c.key} aria-sort={sort.key === c.key ? (sort.dir > 0 ? 'ascending' : 'descending') : 'none'}>
                  <button type="button" className="th-sort" onClick={() => toggle(c.key)}>
                    {c.label}{sort.key === c.key ? (sort.dir > 0 ? ' ↑' : ' ↓') : ''}
                  </button>
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {sorted.map((d) => (
              <tr key={d.doctorId}>
                <td><strong>{d.name}</strong><br /><span className="muted small">{t(d.specialty)}</span></td>
                <td>{d.completed}</td>
                <td>{formatSum(d.revenue)}</td>
                <td>{Number(d.averageCheck) > 0 ? formatSum(d.averageCheck) : '—'}</td>
                <td className={d.noShowPercent >= 15 ? 'cell-bad' : ''}>{d.noShowPercent}%</td>
                <td>{d.returningPercent}%</td>
                <td>{d.rating ? `${d.rating.toFixed(1)} (${d.reviews})` : '—'}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </section>
  )
}

export function Heatmap({ cells }) {
  const map = new Map(cells.map((c) => [`${c.weekday}-${c.hour}`, c.visits]))
  const hours = cells.length ? [...new Set(cells.map((c) => c.hour))].sort((a, b) => a - b) : []
  if (hours.length === 0) return <p className="muted">{t("Bu davrda qabullar yo'q.")}</p>
  const fromH = Math.min(...hours)
  const toH = Math.max(...hours)
  const range = Array.from({ length: toH - fromH + 1 }, (_, i) => fromH + i)
  const max = Math.max(1, ...cells.map((c) => c.visits))
  return (
    <div className="table-wrap">
      <table className="heatmap">
        <thead>
          <tr><th />{range.map((h) => <th key={h} scope="col">{String(h).padStart(2, '0')}</th>)}</tr>
        </thead>
        <tbody>
          {WEEKDAYS.map((w, i) => (
            <tr key={w}>
              <th scope="row">{w}</th>
              {range.map((h) => {
                const v = map.get(`${i + 1}-${h}`) ?? 0
                return (
                  <td key={h} title={t("{0} {1}:00 — {2} ta qabul", { 0: w, 1: String(h).padStart(2, '0'), 2: v })}
                    style={{ background: v ? `rgb(31 107 94 / ${0.12 + (v / max) * 0.88})` : undefined, color: v / max > 0.55 ? '#fff' : undefined }}>
                    {v || ''}
                  </td>
                )
              })}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}

