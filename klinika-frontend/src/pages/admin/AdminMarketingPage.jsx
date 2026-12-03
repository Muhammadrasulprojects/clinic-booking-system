import { useState } from 'react'
import { promoApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Alert from '../../components/Alert.jsx'
import Field from '../../components/Field.jsx'
import Loading from '../../components/Loading.jsx'
import Modal from '../../components/Modal.jsx'
import { formatDate, formatSum } from '../../utils/format.js'
import { t, td } from '../../i18n/index.js'

/** Promo-kodlar: chegirma kodlari (foiz yoki summa, muddat va foydalanish chegarasi bilan). */
export default function AdminMarketingPage() {
  return (
    <div className="container page narrow">
      <h1>{t("Promo-kodlar")}</h1>
      <Promos />
    </div>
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
                  <td><strong>{p.code}</strong><br /><span className="muted small">{td(p.description)}{p.ownerName && ` · ${p.ownerName}`}{p.source !== 'MANUAL' && t(" · taklif")}</span></td>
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
