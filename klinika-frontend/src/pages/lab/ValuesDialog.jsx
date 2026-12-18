import { useState } from 'react'
import { labApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Modal from '../../components/Modal.jsx'
import Alert from '../../components/Alert.jsx'
import Loading from '../../components/Loading.jsx'
import { t } from '../../i18n/index.js'

// Namuna ko'rsatkichlar (kattalar uchun umumiy chegaralar). Laboratoriya o'z normasini qo'llasa, o'zgartiriladi.
const PRESETS = {
  'Umumiy qon tahlili': [
    [t("Gemoglobin"), t("g/l"), 120, 160], [t("Eritrotsitlar"), t("10^12/l"), 3.8, 5.5], [t("Leykotsitlar"), t("10^9/l"), 4, 9],
    [t("Trombotsitlar"), t("10^9/l"), 180, 320], [t("EChT"), t("mm/soat"), 2, 15],
  ],
  'Biokimyo (asosiy)': [
    [t("Glyukoza"), t("mmol/l"), 3.9, 5.9], [t("Umumiy xolesterin"), t("mmol/l"), 0, 5.2], [t("Kreatinin"), t("mkmol/l"), 44, 106],
    ['ALT', t("birlik/l"), 0, 40], ['AST', t("birlik/l"), 0, 40],
  ],
}

const blank = () => ({ name: '', value: '', textValue: '', unit: '', refMin: '', refMax: '' })
const num = (v) => (v === '' || v == null ? null : Number(v))

/** Laborant tahlil ko'rsatkichlarini jadvalga kiritadi. Past/normal/yuqori belgisini tizim o'zi hisoblaydi. */
export default function ValuesDialog({ order, onClose, onDone }) {
  const { data, loading, error: loadError } = useLoad(() => labApi.values(order.id), [order.id])
  const [rows, setRows] = useState(null)
  const [finish, setFinish] = useState(true)
  const fixing = order.status === 'DONE'
  const readOnly = Boolean(order.readOnly)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)

  // Oldin kiritilgan qiymatlar bo'lsa, ular bilan boshlanadi
  const current = rows ?? (data?.length
    ? data.map((v) => ({
      name: v.name, value: v.value == null ? '' : String(Number(v.value)), textValue: v.textValue ?? '', unit: v.unit ?? '',
      refMin: v.refMin == null ? '' : String(Number(v.refMin)), refMax: v.refMax == null ? '' : String(Number(v.refMax)),
    }))
    : [blank()])

  const set = (i, patch) => setRows(current.map((r, j) => (j === i ? { ...r, ...patch } : r)))
  const addPreset = (key) => {
    const existing = current.filter((r) => r.name.trim() || r.value !== '' || r.textValue)
    setRows([...existing, ...PRESETS[key].map(([name, unit, min, max]) => ({ ...blank(), name, unit, refMin: String(min), refMax: String(max) }))])
  }

  const filled = current.filter((r) => r.name.trim())
  const ready = filled.length > 0 && filled.every((r) => r.value !== '' || r.textValue.trim())

  const submit = async (e) => {
    e.preventDefault()
    setBusy(true)
    setError(null)
    try {
      await labApi.saveValues(order.id, filled.map((r) => ({
        name: r.name.trim(), value: num(r.value), textValue: r.textValue.trim() || null, unit: r.unit.trim() || null,
        refMin: num(r.refMin), refMax: num(r.refMax),
      })), fixing || finish)
      onDone(finish)
    } catch (err) {
      setError(err.message)
      setBusy(false)
    }
  }

  return (
    <Modal title={t("Natijalar jadvali: {0}", { 0: order.patientName })} onClose={onClose} wide
      footer={readOnly ? null : <button type="submit" form="values-form" className="btn btn-primary" disabled={busy || !ready}>{busy ? t("Saqlanmoqda") : fixing ? t("Tuzatishni saqlash") : t("Saqlash")}</button>}>
      <form id="values-form" className="stack" onSubmit={submit}>
        <p className="muted small">{t("{0}. Qiymat va norma kiriting: \"past / normada / yuqori\" belgisi o'zi hisoblanadi. Bemor va shifokor natijalarni vaqt bo'yicha solishtira oladi.", { 0: order.title })}</p>
        {fixing && (
          <Alert tone="info">{readOnly
            ? t("Natija yopilganiga 24 soatdan oshdi: faqat ko'rish mumkin.")
            : t("Buyurtma yopilgan. Xato bo'lsa tuzating: bemorga qayta xabar ketmaydi, tuzatish jurnalga yoziladi.")}</Alert>
        )}
        <Alert>{error || loadError?.message}</Alert>
        {loading ? <Loading /> : readOnly ? (
          <div className="table-wrap"><table className="table">
            <thead><tr><th>{t("Ko'rsatkich")}</th><th>{t("Qiymat")}</th><th>{t("Norma")}</th></tr></thead>
            <tbody>
              {(data ?? []).map((v, i) => (
                <tr key={i}>
                  <td>{v.name}</td>
                  <td>{v.value == null ? v.textValue : `${Number(v.value)} ${v.unit ?? ''}`}</td>
                  <td className="muted">{v.refMin == null && v.refMax == null ? '—' : `${v.refMin == null ? '' : Number(v.refMin)}–${v.refMax == null ? '' : Number(v.refMax)}`}</td>
                </tr>
              ))}
              {data?.length === 0 && <tr><td colSpan={3} className="muted">{t("Jadval kiritilmagan (natija fayl ko'rinishida)")}</td></tr>}
            </tbody>
          </table></div>
        ) : (
          <>
            <div className="row-actions">
              {Object.keys(PRESETS).map((k) => (
                <button key={k} type="button" className="btn btn-ghost btn-sm" onClick={() => addPreset(k)}>+ {t(k)}</button>
              ))}
            </div>
            <div className="values-grid">
              <div className="values-head" aria-hidden="true">
                <span>{t("Ko'rsatkich")}</span><span>{t("Qiymat")}</span><span>{t("Birlik")}</span><span>{t("Norma dan")}</span><span>{t("gacha")}</span><span />
              </div>
              {current.map((r, i) => (
                <div key={i} className="values-row">
                  <input aria-label={t("Ko'rsatkich nomi")} placeholder={t("Gemoglobin")} value={r.name} maxLength={100} onChange={(e) => set(i, { name: e.target.value })} />
                  <input aria-label={t("Qiymat")} type="number" step="any" value={r.value} placeholder={t("son")} onChange={(e) => set(i, { value: e.target.value })} />
                  <input aria-label={t("Birlik")} placeholder={t("Birlik")} value={r.unit} maxLength={30} onChange={(e) => set(i, { unit: e.target.value })} />
                  <input aria-label={t("Norma: eng kami")} placeholder={t("Norma dan")} type="number" step="any" value={r.refMin} onChange={(e) => set(i, { refMin: e.target.value })} />
                  <input aria-label={t("Norma: eng ko'pi")} placeholder={t("gacha")} type="number" step="any" value={r.refMax} onChange={(e) => set(i, { refMax: e.target.value })} />
                  <button type="button" className="icon-btn" aria-label={t("Qatorni olib tashlash")} onClick={() => setRows(current.filter((_, j) => j !== i))}>×</button>
                  {r.value === '' && r.name.trim() && (
                    <input className="values-text" aria-label={t("Matnli natija")} placeholder={t("Son bo'lmasa, matn: masalan, A(II) Rh+")} value={r.textValue}
                      maxLength={100} onChange={(e) => set(i, { textValue: e.target.value })} />
                  )}
                </div>
              ))}
            </div>
            <div>
              <button type="button" className="btn btn-ghost btn-sm" disabled={current.length >= 60} onClick={() => setRows([...current, blank()])}>{t("Qator qo'shish")}</button>
            </div>
            {!fixing && (
              <label className="checkbox">
                <input type="checkbox" checked={finish} onChange={(e) => setFinish(e.target.checked)} />
                {t("Tayyor: buyurtmani yopish va bemorga xabar yuborish")}
              </label>
            )}
          </>
        )}
      </form>
    </Modal>
  )
}
