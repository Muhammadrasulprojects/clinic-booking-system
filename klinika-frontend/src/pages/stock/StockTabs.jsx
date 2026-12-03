import { useState } from 'react'
import { stockApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Loading from '../../components/Loading.jsx'
import Alert from '../../components/Alert.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import { formatDateTime, formatMoney } from '../../utils/format.js'
import { t, td } from '../../i18n/index.js'
import { MOVEMENT, qty } from './stockLabels.js'

/** Ombor sahifasidagi yorliqlar: harakatlar tarixi, berish navbati, buyurtma tavsiyasi, ombor qiymati. */

export function History() {
  const { data, error, loading } = useLoad(() => stockApi.movements(null, 100), [], 'stock:movements')
  return (
    <>
      <Alert>{error?.message}</Alert>
      {loading && !data ? <Loading /> : data?.length === 0 ? <EmptyState title={t("Harakatlar hali yo'q")} /> : data && (
        <div className="table-wrap">
          <table className="table">
            <thead><tr><th>{t("Vaqt")}</th><th>{t("Mahsulot")}</th><th>{t("Amal")}</th><th className="num">{t("Miqdor")}</th><th>{t("Kim")}</th></tr></thead>
            <tbody>
              {data.map((m) => (
                <tr key={m.id}>
                  <td>{formatDateTime(m.createdAt)}</td>
                  <td>{m.itemName}{m.reason && <div className="muted small">{td(m.reason)}</div>}</td>
                  <td>{MOVEMENT[m.type]}</td>
                  <td className="num"><strong className={Number(m.quantity) < 0 ? 'amount-neg' : ''}>{Number(m.quantity) > 0 ? '+' : ''}{qty(m.quantity)}</strong> {m.unit}</td>
                  <td className="muted">{m.createdByName}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </>
  )
}

/** Retseptda ombor dorisi bor qabullar: bir bosishda berish. */

export function PendingTab({ data, onDone }) {
  const [busyId, setBusyId] = useState(null)
  const [error, setError] = useState(null)
  const give = async (p) => {
    setBusyId(p.appointmentId)
    setError(null)
    try {
      const left = await stockApi.dispenseAppointment(p.appointmentId)
      onDone(left ? t("{0}: ba'zi dorilar yetmadi, navbatda qoldi", { 0: p.patientName }) : t("{0}: dorilar berildi", { 0: p.patientName }))
    } catch (err) {
      setError(err.message)
    } finally {
      setBusyId(null)
    }
  }
  if (data.loading && !data.data) return <Loading />
  if (!data.data?.length) {
    return <EmptyState title={t("Berilishi kerak bo'lgan dori yo'q")}>{t("Shifokor retseptga ombordagi dorini qo'shsa, u avtomatik beriladi. Yetmaganlari shu yerda ko'rinadi.")}</EmptyState>
  }
  return (
    <div className="stack">
      <Alert>{error}</Alert>
      <ul className="pending-list">
        {data.data.map((p) => {
          const canAny = p.lines.some((l) => l.enough)
          return (
            <li key={p.appointmentId} className="pending-card">
              <div className="pending-head">
                <div>
                  <strong>{p.patientName}</strong>
                  <div className="muted small">{p.doctorName}, {formatDateTime(p.visitAt)}</div>
                </div>
                <button type="button" className="btn btn-primary btn-sm" disabled={busyId === p.appointmentId || !canAny} onClick={() => give(p)}>
                  {busyId === p.appointmentId ? t("Berilmoqda") : t("Hammasini berish")}
                </button>
              </div>
              <ul className="pending-lines">
                {p.lines.map((l) => (
                  <li key={l.itemId}>
                    <span>{l.name}: <strong>{qty(l.remaining)} {l.unit}</strong>{l.amount != null && <span className="muted small"> · {formatMoney(l.amount)}</span>}{Number(l.dispensed) > 0 && <span className="muted small">{' '}{t("(berilgan {0})", { 0: qty(l.dispensed) })}</span>}</span>
                    {l.enough ? <span className="badge badge-confirmed">{t("Bor")}</span> : <span className="badge badge-danger">{t("Yetmaydi (mavjud {0})", { 0: qty(l.available) })}</span>}
                  </li>
                ))}
              </ul>
            </li>
          )
        })}
      </ul>
    </div>
  )
}

/** Zaxirasi kam mahsulotlar va buyurtma tavsiyasi. Nusxalash — yetkazib beruvchiga yuborish uchun. */
export function ReorderTab({ data, items, onReceive }) {
  const [copied, setCopied] = useState(false)
  if (data.loading && !data.data) return <Loading />
  if (!data.data?.length) return <EmptyState title={t("Buyurtma kerak emas")}>{t("Zaxirasi kam qolgan mahsulot yo'q.")}</EmptyState>
  const text = data.data.map((r) => `${r.name} — ${qty(r.suggested)} ${r.unit}`).join('\n')
  const copy = async () => {
    try {
      await navigator.clipboard.writeText(text)
      setCopied(true)
      setTimeout(() => setCopied(false), 2000)
    } catch { /* clipboard bloklangan */ }
  }
  return (
    <div className="stack">
      <p className="muted small">{t("Tavsiya: minimal qoldiqning ikki barobari yoki oxirgi 30 kunlik sarfdan qaysi biri ko'p bo'lsa, shuncha zaxira.")}</p>
      <div className="table-wrap">
        <table className="table">
          <thead><tr><th>{t("Mahsulot")}</th><th className="num">{t("Mavjud")}</th><th className="num">{t("30 kunda sarf")}</th><th className="num">{t("Buyurtma")}</th><th /></tr></thead>
          <tbody>
            {data.data.map((r) => (
              <tr key={r.itemId}>
                <td>{r.name}</td>
                <td className="num">{qty(r.available)} {r.unit}</td>
                <td className="num">{qty(r.consumed30)} {r.unit}</td>
                <td className="num"><strong>{qty(r.suggested)} {r.unit}</strong></td>
                <td><button type="button" className="btn btn-ghost btn-sm" onClick={() => onReceive(items.find((i) => i.id === r.itemId) ?? { id: r.itemId, name: r.name, unit: r.unit }, r.suggested)}>{t("Kirim")}</button></td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <div><button type="button" className="btn btn-ghost" onClick={copy}>{copied ? t("Nusxalandi") : t("Ro'yxatni nusxalash")}</button></div>
    </div>
  )
}

/** Ombordagi tovar qiymati: kirim narxi bo'yicha (tannarx) va sotish narxi bo'yicha. Narxi kiritilganlari hisoblanadi. */
export function StockValue({ items }) {
  if (!items?.length) return null
  const active = items.filter((i) => i.active)
  const cost = active.reduce((sum, i) => sum + (i.stockCost != null ? Number(i.stockCost) : 0), 0)
  const retail = active.reduce((sum, i) => sum + (i.price != null ? Number(i.price) * Number(i.available) : 0), 0)
  const noPrice = active.filter((i) => i.price == null).length
  if (cost === 0 && retail === 0 && noPrice === 0) return null
  return (
    <div className="stock-value">
      <span>{t("Qoldiq qiymati (kirim narxida):")} <strong>{formatMoney(cost)}</strong></span>
      <span>{t("Sotish narxida:")} <strong>{formatMoney(retail)}</strong></span>
      {noPrice > 0 && <span className="muted small">{t("{0} ta mahsulotda narx kiritilmagan", { 0: noPrice })}</span>}
    </div>
  )
}
