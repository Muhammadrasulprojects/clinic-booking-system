import { useState } from 'react'
import { packageApi, promoApi, adminApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Alert from '../../components/Alert.jsx'
import Field from '../../components/Field.jsx'
import Loading from '../../components/Loading.jsx'
import Modal from '../../components/Modal.jsx'
import { formatDate, formatSum } from '../../utils/format.js'
import { t } from '../../i18n/index.js'

/** Xizmat paketlari va promo-kodlarni boshqarish. */
export default function AdminMarketingPage() {
  const [tab, setTab] = useState('packages')
  return (
    <div className="container page narrow">
      <h1>{t("Paket va promo-kodlar")}</h1>
      <div className="tabs" role="tablist">
        <button type="button" role="tab" aria-selected={tab === 'packages'} className={`tab${tab === 'packages' ? ' is-active' : ''}`} onClick={() => setTab('packages')}>{t("Xizmat paketlari")}</button>
        <button type="button" role="tab" aria-selected={tab === 'promos'} className={`tab${tab === 'promos' ? ' is-active' : ''}`} onClick={() => setTab('promos')}>{t("Promo-kodlar")}</button>
      </div>
      {tab === 'packages' ? <Packages /> : <Promos />}
    </div>
  )
}

function Packages() {
  const { data, error, loading, reload } = useLoad(() => packageApi.adminList(), [], 'admin:packages')
  const [editing, setEditing] = useState(null)
  return (
    <section>
      <div className="toolbar">
        <p className="muted measure">{t("Paket: bir nechta xizmat bitta arzon narxda. Bemor oldindan to'laydi, keyin xizmatlarni ishlatadi.")}</p>
        <button type="button" className="btn btn-primary" onClick={() => setEditing('new')}>{t("Yangi paket")}</button>
      </div>
      <Alert>{error?.message}</Alert>
      {loading && !data ? <Loading /> : (
        <ul className="plain-list panel">
          {data?.length === 0 && <li className="plain-row muted">{t("Hali paket yo'q.")}</li>}
          {data?.map((p) => (
            <li key={p.id} className={`plain-row${p.active ? '' : ' row-muted'}`}>
              <span className="grow">
                <strong>{p.name}</strong> {!p.active && <span className="badge badge-muted">{t("O'chirilgan")}</span>}
                <br /><span className="muted small">{t("{0} · {1} kun", { 0: p.items.map((i) => `${i.serviceName} × ${i.quantity}`).join(', '), 1: p.validDays })}</span>
              </span>
              <span><strong>{formatSum(p.price)}</strong><br /><span className="muted small">{t("alohida {0}", { 0: formatSum(p.regularPrice) })}</span></span>
              <button type="button" className="btn btn-ghost btn-sm" onClick={() => setEditing(p)}>{t("Tahrirlash")}</button>
            </li>
          ))}
        </ul>
      )}
      {editing && <PackageDialog pack={editing === 'new' ? null : editing} onClose={() => setEditing(null)} onSaved={() => { setEditing(null); reload() }} />}
    </section>
  )
}

function PackageDialog({ pack, onClose, onSaved }) {
  const { data: doctors } = useLoad(() => adminApi.doctors({ size: 100 }), [])
  const [serviceOptions, setServiceOptions] = useState([])
  const [form, setForm] = useState({
    name: pack?.name ?? '', description: pack?.description ?? '', price: pack?.price ?? '', validDays: pack?.validDays ?? 90, active: pack?.active ?? true,
    items: pack?.items.map((i) => ({ serviceId: String(i.serviceId), quantity: i.quantity })) ?? [{ serviceId: '', quantity: 1 }],
  })
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)

  // Barcha shifokorlarning xizmatlarini bir ro'yxatga yig'amiz
  useLoad(async () => {
    const list = doctors?.content ?? []
    const all = await Promise.all(list.map((d) => adminApi.services(d.id).then((s) => s.filter((x) => x.active !== false).map((x) => ({ ...x, doctorName: d.fullName }))).catch(() => [])))
    setServiceOptions(all.flat())
    return null
  }, [doctors])

  const setItem = (i, patch) => setForm({ ...form, items: form.items.map((it, k) => (k === i ? { ...it, ...patch } : it)) })
  const onChange = (e) => setForm({ ...form, [e.target.name]: e.target.type === 'checkbox' ? e.target.checked : e.target.value })

  const submit = async (e) => {
    e.preventDefault()
    setBusy(true)
    setError(null)
    const body = {
      name: form.name.trim(), description: form.description.trim() || null, price: Number(form.price), validDays: Number(form.validDays), active: form.active,
      items: form.items.filter((i) => i.serviceId).map((i) => ({ serviceId: Number(i.serviceId), quantity: Number(i.quantity) })),
    }
    try {
      await (pack ? packageApi.update(pack.id, body) : packageApi.create(body))
      onSaved()
    } catch (err) {
      setError(err.fieldErrors ? Object.values(err.fieldErrors)[0] : err.message)
      setBusy(false)
    }
  }

  return (
    <Modal title={pack ? t("Paketni tahrirlash") : t("Yangi paket")} onClose={onClose}>
      <form className="stack" onSubmit={submit}>
        <Alert>{error}</Alert>
        <Field label={t("Nomi")} name="name" maxLength={150} value={form.name} onChange={onChange} required placeholder={t("Masalan, Yurak tekshiruvi")} />
        <Field label={t("Tavsif")} name="description" maxLength={500} value={form.description} onChange={onChange} />
        <fieldset className="stack">
          <legend className="h4">{t("Paketdagi xizmatlar")}</legend>
          {form.items.map((it, i) => (
            <div key={i} className="inline-form">
              <select aria-label={t("Xizmat")} value={it.serviceId} onChange={(e) => setItem(i, { serviceId: e.target.value })} required>
                <option value="">{t("Xizmatni tanlang")}</option>
                {serviceOptions.map((s) => <option key={s.id} value={s.id}>{s.name} ({s.doctorName}, {formatSum(s.price)})</option>)}
              </select>
              <input type="number" min="1" max="100" aria-label={t("Soni")} style={{ width: '5rem' }} value={it.quantity} onChange={(e) => setItem(i, { quantity: e.target.value })} />
              {form.items.length > 1 && <button type="button" className="btn btn-ghost btn-sm" onClick={() => setForm({ ...form, items: form.items.filter((_, k) => k !== i) })}>×</button>}
            </div>
          ))}
          <div><button type="button" className="btn btn-ghost btn-sm" onClick={() => setForm({ ...form, items: [...form.items, { serviceId: '', quantity: 1 }] })}>{t("+ Xizmat qo'shish")}</button></div>
        </fieldset>
        <div className="grid-2">
          <Field label={t("Paket narxi (so'm)")} name="price" type="number" min="1" step="1000" value={form.price} onChange={onChange} required />
          <Field label={t("Amal qilish muddati (kun)")} name="validDays" type="number" min="1" max="1095" value={form.validDays} onChange={onChange} required />
        </div>
        <label className="checkbox"><input type="checkbox" name="active" checked={form.active} onChange={onChange} />{' '}{t("Sotuvda")}</label>
        <div><button type="submit" className="btn btn-primary" disabled={busy}>{t("Saqlash")}</button></div>
      </form>
    </Modal>
  )
}

function Promos() {
  const { data, error, loading, reload } = useLoad(() => promoApi.list(), [], 'admin:promos')
  const [editing, setEditing] = useState(null)
  return (
    <section>
      <div className="toolbar">
        <p className="muted measure">{t("Registrator to'lov paytida kodni kiritadi, chegirma hisobga avtomatik qo'llanadi. Do'st taklifi kuponlari (\"Taklif\") tizim tomonidan beriladi.")}</p>
        <button type="button" className="btn btn-primary" onClick={() => setEditing('new')}>{t("Yangi kod")}</button>
      </div>
      <Alert>{error?.message}</Alert>
      {loading && !data ? <Loading /> : (
        <div className="table-wrap">
          <table className="table">
            <thead><tr><th>{t("Kod")}</th><th>{t("Chegirma")}</th><th>{t("Muddati")}</th><th>{t("Ishlatilgan")}</th><th /></tr></thead>
            <tbody>
              {data?.map((p) => (
                <tr key={p.id} className={p.active ? '' : 'row-muted'}>
                  <td><strong>{p.code}</strong><br /><span className="muted small">{p.description}{p.ownerName && ` · ${p.ownerName}`}{p.source !== 'MANUAL' && t(" · taklif")}</span></td>
                  <td>{p.kind === 'PERCENT' ? `${Number(p.value)}%` : formatSum(p.value)}{p.maxDiscount && <><br /><span className="muted small">{t("eng ko'pi {0}", { 0: formatSum(p.maxDiscount) })}</span></>}</td>
                  <td>{p.validFrom || p.validTo ? `${p.validFrom ? formatDate(p.validFrom) : '…'} – ${p.validTo ? formatDate(p.validTo) : '…'}` : t("Cheklanmagan")}</td>
                  <td>{p.usedCount}{p.maxUses ? ` / ${p.maxUses}` : ''}</td>
                  <td className="table-actions">{p.source === 'MANUAL' && <button type="button" className="btn btn-ghost btn-sm" onClick={() => setEditing(p)}>{t("Tahrirlash")}</button>}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {editing && <PromoDialog promo={editing === 'new' ? null : editing} onClose={() => setEditing(null)} onSaved={() => { setEditing(null); reload() }} />}
    </section>
  )
}

function PromoDialog({ promo, onClose, onSaved }) {
  const [form, setForm] = useState({
    code: promo?.code ?? '', description: promo?.description ?? '', kind: promo?.kind ?? 'PERCENT', value: promo?.value ?? '',
    minAmount: promo?.minAmount ?? '', maxDiscount: promo?.maxDiscount ?? '', validFrom: promo?.validFrom ?? '', validTo: promo?.validTo ?? '',
    maxUses: promo?.maxUses ?? '', oncePerPatient: promo?.oncePerPatient ?? true, active: promo?.active ?? true,
  })
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  const onChange = (e) => setForm({ ...form, [e.target.name]: e.target.type === 'checkbox' ? e.target.checked : e.target.value })
  const num = (v) => (v === '' ? null : Number(v))

  const submit = async (e) => {
    e.preventDefault()
    setBusy(true)
    setError(null)
    const body = {
      code: form.code.trim().toUpperCase(), description: form.description.trim() || null, kind: form.kind, value: Number(form.value),
      minAmount: num(form.minAmount), maxDiscount: num(form.maxDiscount), validFrom: form.validFrom || null, validTo: form.validTo || null,
      maxUses: num(form.maxUses), oncePerPatient: form.oncePerPatient, active: form.active,
    }
    try {
      await (promo ? promoApi.update(promo.id, body) : promoApi.create(body))
      onSaved()
    } catch (err) {
      setError(err.fieldErrors ? Object.values(err.fieldErrors)[0] : err.message)
      setBusy(false)
    }
  }

  return (
    <Modal title={promo ? t("Promo-kodni tahrirlash") : t("Yangi promo-kod")} onClose={onClose}>
      <form className="stack" onSubmit={submit}>
        <Alert>{error}</Alert>
        <div className="grid-2">
          <Field label={t("Kod")} name="code" maxLength={30} value={form.code} onChange={onChange} required placeholder="YANGIYIL" />
          <Field label={t("Izoh")} name="description" maxLength={200} value={form.description} onChange={onChange} />
          <Field label={t("Turi")} name="kind" as="select" value={form.kind} onChange={onChange}>
            <option value="PERCENT">{t("Foiz (%)")}</option><option value="FIXED">{t("Qat'iy summa (so'm)")}</option>
          </Field>
          <Field label={form.kind === 'PERCENT' ? t("Foiz") : t("Summa (so'm)")} name="value" type="number" min="1" step="any" value={form.value} onChange={onChange} required />
          <Field label={t("Eng kam hisob (so'm)")} name="minAmount" type="number" min="0" value={form.minAmount} onChange={onChange} hint={t("Ixtiyoriy")} />
          {form.kind === 'PERCENT' && <Field label={t("Chegirma chegarasi (so'm)")} name="maxDiscount" type="number" min="1" value={form.maxDiscount} onChange={onChange} hint={t("Ixtiyoriy")} />}
          <Field label={t("Boshlanishi")} name="validFrom" type="date" value={form.validFrom} onChange={onChange} />
          <Field label={t("Tugashi")} name="validTo" type="date" value={form.validTo} onChange={onChange} />
          <Field label={t("Jami necha marta")} name="maxUses" type="number" min="1" value={form.maxUses} onChange={onChange} hint={t("Bo'sh: cheklanmagan")} />
        </div>
        <label className="checkbox"><input type="checkbox" name="oncePerPatient" checked={form.oncePerPatient} onChange={onChange} />{' '}{t("Har bir bemor faqat bir marta ishlatadi")}</label>
        <label className="checkbox"><input type="checkbox" name="active" checked={form.active} onChange={onChange} />{' '}{t("Faol")}</label>
        <div><button type="submit" className="btn btn-primary" disabled={busy}>{t("Saqlash")}</button></div>
      </form>
    </Modal>
  )
}
