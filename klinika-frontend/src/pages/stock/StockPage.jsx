import { useState } from 'react'
import { stockApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import { useLive } from '../../hooks/useLive.js'
import Loading from '../../components/Loading.jsx'
import Alert from '../../components/Alert.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import { formatDate, formatMoney } from '../../utils/format.js'
import { t } from '../../i18n/index.js'
import { KINDS, qty } from './stockLabels.js'
import { ItemDialog, ReceiveDialog, DispenseDialog, BatchesDialog } from './StockDialogs.jsx'
import { History, PendingTab, ReorderTab, StockValue } from './StockTabs.jsx'

/** Ombor: dori va sarf materiallari qoldig'i, kirim, berish, yaroqlilik muddati va "kam qoldi" ogohlantirishi. */
export default function StockPage() {
  const [tab, setTab] = useState('items')
  const [notice, setNotice] = useState(null)
  const [dialog, setDialog] = useState(null) // { type, item }
  const [query, setQuery] = useState('')
  const [filter, setFilter] = useState('all') // all | low | expiring | inactive
  const items = useLoad(() => stockApi.items(false), [], 'stock:items')
  const alerts = useLoad(() => stockApi.alerts(), [], 'stock:alerts')
  const pending = useLoad(() => stockApi.pending().catch(() => []), [])
  const reorder = useLoad(() => stockApi.reorder().catch(() => []), [])

  // Ombor o'zgarsa yoki shifokor yangi retsept yozsa, ro'yxatlar o'zi yangilanadi
  useLive(['stock', 'appointments'], () => {
    items.reload()
    alerts.reload()
    pending.reload()
    reorder.reload()
  })

  const refresh = (msg) => {
    setDialog(null)
    if (msg) setNotice(msg)
    items.reload()
    alerts.reload()
    pending.reload()
    reorder.reload()
  }

  const expiringIds = new Set((alerts.data?.expiring ?? []).map((b) => b.itemId))
  const needle = query.trim().toLowerCase()
  const shown = (items.data ?? []).filter((i) =>
    (!needle || i.name.toLowerCase().includes(needle)) &&
    (filter === 'all' ? i.active : filter === 'low' ? i.active && i.low : filter === 'expiring' ? expiringIds.has(i.id) : !i.active))
  const pendingCount = pending.data?.length ?? 0

  return (
    <div className="container page">
      <div className="page-head">
        <h1>{t("Ombor")}</h1>
        <button type="button" className="btn btn-primary" onClick={() => setDialog({ type: 'item' })}>{t("Yangi mahsulot")}</button>
      </div>
      <Alert tone="success" onClose={() => setNotice(null)}>{notice}</Alert>
      <Alert>{items.error?.message || alerts.error?.message}</Alert>

      {alerts.data && (alerts.data.low.length > 0 || alerts.data.expiring.length > 0) && (
        <div className="stock-alerts">
          {alerts.data.low.length > 0 && (
            <div className="alert alert-info">
              <span><strong>{t("Kam qolgan:")}</strong> {alerts.data.low.map((i) => `${i.name} (${qty(i.available)} ${i.unit})`).join(', ')}</span>
            </div>
          )}
          {alerts.data.expiring.length > 0 && (
            <div className="alert alert-error">
              <span>
                <strong>{t("Muddati o'tgan yoki yaqin:")}</strong>{' '}
                {alerts.data.expiring.map((b) => `${b.itemName} ${b.batchNo ? `(${b.batchNo}) ` : ''}— ${formatDate(b.expiresOn)}${b.expired ? t(", muddati o'tgan") : ''}`).join('; ')}
              </span>
            </div>
          )}
        </div>
      )}

      <div className="tabs" role="tablist">
        <button type="button" role="tab" aria-selected={tab === 'items'} className={`tab${tab === 'items' ? ' is-active' : ''}`} onClick={() => setTab('items')}>{t("Qoldiq")}</button>
        <button type="button" role="tab" aria-selected={tab === 'pending'} className={`tab${tab === 'pending' ? ' is-active' : ''}`} onClick={() => setTab('pending')}>
          {t("Berish navbati")}{pendingCount > 0 && <span className="unread-dot" aria-label={t("berilmagan retseptlar")}>{pendingCount}</span>}
        </button>
        <button type="button" role="tab" aria-selected={tab === 'reorder'} className={`tab${tab === 'reorder' ? ' is-active' : ''}`} onClick={() => setTab('reorder')}>{t("Buyurtma ro'yxati")}</button>
        <button type="button" role="tab" aria-selected={tab === 'history'} className={`tab${tab === 'history' ? ' is-active' : ''}`} onClick={() => setTab('history')}>{t("Tarix")}</button>
      </div>

      {tab === 'items' && (
        <>
        <div className="stock-toolbar">
          <input type="search" className="input" placeholder={t("Mahsulot qidirish")} aria-label={t("Mahsulot qidirish")} value={query} onChange={(e) => setQuery(e.target.value)} />
          <div className="chips" role="group" aria-label={t("Filtr")}>
            {[['all', t("Barchasi")], ['low', t("Kam qolgan")], ['expiring', t("Muddati yaqin")], ['inactive', t("Faol emas")]].map(([k, label]) => (
              <button key={k} type="button" className={`chip${filter === k ? ' is-active' : ''}`} aria-pressed={filter === k} onClick={() => setFilter(k)}>{label}</button>
            ))}
          </div>
        </div>
        <StockValue items={items.data} />
        {items.loading && !items.data ? <Loading /> : items.data?.length === 0 ? (
          <EmptyState title={t("Ombor bo'sh")}>{t("\"Yangi mahsulot\" tugmasi bilan dori yoki sarf materialini qo'shing, keyin kirim qiling.")}</EmptyState>
        ) : items.data && (
          <div className="table-wrap">
            <table className="table">
              <thead>
                <tr><th>{t("Mahsulot")}</th><th className="num">{t("Mavjud")}</th><th className="num">{t("Narx")}</th><th>{t("Eng yaqin muddat")}</th><th>{t("Holat")}</th><th>{t("Amallar")}</th></tr>
              </thead>
              <tbody>
                {shown.map((i) => (
                  <tr key={i.id} className={i.active ? '' : 'row-muted'}>
                    <td>{i.name}<div className="muted small">{KINDS[i.kind]}{!i.active && t(", faol emas")}</div></td>
                    <td className="num">
                      <strong>{qty(i.available)}</strong> {i.unit}
                      {Number(i.total) !== Number(i.available) && <div className="muted small">{t("muddati o'tgani bilan {0}", { 0: qty(i.total) })}</div>}
                    </td>
                    <td className="num nowrap">
                      {i.price != null ? <>{formatMoney(i.price)}<div className="muted small">{t("1 {0} uchun", { 0: i.unit })}</div></> : <span className="muted">—</span>}
                    </td>
                    <td>{i.nearestExpiry ? formatDate(i.nearestExpiry) : '—'}</td>
                    <td>{i.low ? <span className="badge badge-danger">{t("Kam qoldi")}</span> : <span className="badge badge-confirmed">{t("Yetarli")}</span>}</td>
                    <td>
                      <div className="row-actions">
                        {i.active && <button type="button" className="btn btn-ghost btn-sm" onClick={() => setDialog({ type: 'receive', item: i })}>{t("Kirim")}</button>}
                        {i.active && <button type="button" className="btn btn-ghost btn-sm" onClick={() => setDialog({ type: 'dispense', item: i })}>{t("Berish")}</button>}
                        <button type="button" className="btn btn-ghost btn-sm" onClick={() => setDialog({ type: 'batches', item: i })}>{t("Partiyalar")}</button>
                        <button type="button" className="btn btn-ghost btn-sm" onClick={() => setDialog({ type: 'item', item: i })}>{t("Tahrirlash")}</button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
        {items.data && shown.length === 0 && items.data.length > 0 && <p className="muted">{t("Hech narsa topilmadi.")}</p>}
        </>
      )}
      {tab === 'pending' && <PendingTab data={pending} onDone={refresh} />}
      {tab === 'reorder' && <ReorderTab data={reorder} items={items.data ?? []} onReceive={(item, qty) => setDialog({ type: 'receive', item, qty })} />}
      {tab === 'history' && <History />}

      {dialog?.type === 'item' && <ItemDialog item={dialog.item} onClose={() => setDialog(null)} onDone={refresh} />}
      {dialog?.type === 'receive' && <ReceiveDialog item={dialog.item} initialQty={dialog.qty} onClose={() => setDialog(null)} onDone={refresh} />}
      {dialog?.type === 'dispense' && <DispenseDialog item={dialog.item} onClose={() => setDialog(null)} onDone={refresh} />}
      {dialog?.type === 'batches' && <BatchesDialog item={dialog.item} onClose={() => setDialog(null)} onChanged={() => { items.reload(); alerts.reload() }} />}
    </div>
  )
}
