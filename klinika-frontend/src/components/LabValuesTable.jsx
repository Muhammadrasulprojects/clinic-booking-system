import { useMemo } from 'react'
import { formatDayMonth } from '../utils/format.js'
import { t } from '../i18n/index.js'

const FLAG = { LOW: { arrow: '↓', cls: 'flag-low', label: t("Past") }, HIGH: { arrow: '↑', cls: 'flag-high', label: t("Yuqori") }, NORMAL: { arrow: '', cls: 'flag-ok', label: t("Normada") } }

/**
 * Tahlil ko'rsatkichlari jadvali: har bir qator — bitta ko'rsatkich, ustunlar — o'lchangan kunlar (eskisi chapda).
 * Rang va strelka normadan chiqqanini ko'rsatadi (rangga tayanmaslik uchun matnli belgi ham bor). Eng ko'pi bilan 6 ta oxirgi kun.
 */
export default function LabValuesTable({ values, translate = false }) {
  const tr = translate ? t : (s) => s
  const { days, rows } = useMemo(() => {
    const dayOf = (v) => v.measuredAt.split('T')[0]
    const days = [...new Set(values.map(dayOf))].sort().slice(-6)
    const byName = new Map()
    values.forEach((v) => {
      if (!byName.has(v.name)) byName.set(v.name, [])
      byName.get(v.name).push(v)
    })
    const rows = [...byName.entries()].map(([name, list]) => {
      const sorted = [...list].sort((a, b) => a.measuredAt.localeCompare(b.measuredAt))
      const last = sorted[sorted.length - 1]
      const cells = days.map((d) => [...sorted].reverse().find((v) => dayOf(v) === d) ?? null)
      return { name, last, cells }
    })
    return { days, rows }
  }, [values])

  const range = (v) => (v.refMin != null && v.refMax != null ? `${Number(v.refMin)}–${Number(v.refMax)}`
    : v.refMin != null ? `≥ ${Number(v.refMin)}` : v.refMax != null ? `≤ ${Number(v.refMax)}` : '—')

  return (
    <div className="table-wrap">
      <table className="table lab-values">
        <thead>
          <tr>
            <th>{tr(t("Ko'rsatkich"))}</th>
            <th>{tr(t("Norma"))}</th>
            {days.map((d) => <th key={d} className="num">{formatDayMonth(d)}</th>)}
          </tr>
        </thead>
        <tbody>
          {rows.map((r) => (
            <tr key={r.name}>
              <td>{r.name}{r.last.unit && <span className="muted small"> {r.last.unit}</span>}</td>
              <td className="muted">{range(r.last)}</td>
              {r.cells.map((c, i) => {
                if (!c) return <td key={days[i]} className="num muted">—</td>
                const f = c.flag ? FLAG[c.flag] : null
                return (
                  <td key={days[i]} className={`num ${f?.cls ?? ''}`}>
                    <strong>{c.value != null ? Number(c.value) : c.textValue}</strong>
                    {f && f.arrow && <span title={tr(f.label)}> {f.arrow}<span className="sr-only"> {tr(f.label)}</span></span>}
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
