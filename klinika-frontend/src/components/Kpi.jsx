/** Ko'rsatkich kartochkasi. <dl className="kpis"> ichida ishlatiladi. */
export default function Kpi({ label, value, hint, wide }) {
  return (
    <div className={`kpi${wide ? ' kpi-wide' : ''}`}>
      <dt>{label}</dt>
      <dd>
        <span className={`kpi-value${String(value).length > 9 ? ' kpi-value-sm' : ''}`}>{value}</span>
        {hint && <span className="kpi-hint">{hint}</span>}
      </dd>
    </div>
  )
}
