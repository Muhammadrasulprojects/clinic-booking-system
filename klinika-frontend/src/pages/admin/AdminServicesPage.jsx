import { useMemo, useState } from 'react'
import { adminApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Loading from '../../components/Loading.jsx'
import Alert from '../../components/Alert.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import Field from '../../components/Field.jsx'
import Modal from '../../components/Modal.jsx'
import ConfirmDialog from '../../components/ConfirmDialog.jsx'
import { formatDuration, formatMoney } from '../../utils/format.js'
import { t } from '../../i18n/index.js'

/**
 * Xizmatlar katalogi: xizmat bir marta yaratiladi va unga shifokorlar ulanadi.
 * Shifokor sahifasida qo'shilgan xizmat ham shu yerda ko'rinadi (nomi bo'yicha birlashadi).
 */
export default function AdminServicesPage() {
  const { data, error, loading, reload } = useLoad(() => adminApi.serviceCatalog(), [], 'admin:catalog')
  const { data: doctorPage } = useLoad(() => adminApi.doctors({ page: 0, size: 100 }), [], 'admin:doctors100p')
  const doctors = (doctorPage?.content ?? []).filter((d) => d.active !== false)
  const [q, setQ] = useState('')
  const [editing, setEditing] = useState(null) // null | 'new' | entry
  const [toDelete, setToDelete] = useState(null)
  const [notice, setNotice] = useState(null)
  const [actionError, setActionError] = useState(null)

  const visible = useMemo(() => {
    const text = q.trim().toLowerCase()
    return (data ?? []).filter((e) => !text || e.name.toLowerCase().includes(text)
      || e.doctors.some((d) => d.doctorName.toLowerCase().includes(text)))
  }, [data, q])

  const toggle = async (e) => {
    setActionError(null)
    try {
      await adminApi.setCatalogActive(e.id, !e.active)
      reload()
    } catch (err) {
      setActionError(err.message)
    }
  }

  return (
    <div className="container page">
      <div className="page-head">
        <h1>{t("Xizmatlar")}</h1>
        <button type="button" className="btn btn-primary" onClick={() => setEditing('new')}>
          {t("Xizmat yaratish")}
        </button>
      </div>
      <p className="muted measure">
        {t("Xizmatni bir marta yarating va uni ko'rsatadigan shifokorlarni belgilang. Har bir shifokorda narx alohida bo'lishi mumkin: uni shifokor sahifasidagi \"Xizmatlar\" oynasida o'zgartiring. Shifokor sahifasida qo'shilgan xizmat ham bu yerda chiqadi.")}
      </p>

      <div className="filters">
        <Field label={t("Qidirish (xizmat yoki shifokor)")} name="q" type="search" value={q} onChange={(e) => setQ(e.target.value)} />
      </div>

      <Alert tone="success" onClose={() => setNotice(null)}>{notice}</Alert>
      <Alert onClose={() => setActionError(null)}>{actionError}</Alert>
      <Alert>{error?.message}</Alert>

      {loading && !data ? (
        <Loading />
      ) : visible.length === 0 ? (
        <EmptyState title={t("Xizmatlar yo'q")}>{q && t("Qidiruvni o'zgartirib ko'ring.")}</EmptyState>
      ) : (
        <div className="table-wrap">
          <table className="table">
            <thead>
              <tr>
                <th>{t("Xizmat")}</th>
                <th>{t("Narx")}</th>
                <th>{t("Shifokorlar")}</th>
                <th><span className="visually-hidden">{t("Amallar")}</span></th>
              </tr>
            </thead>
            <tbody>
              {visible.map((e) => {
                const active = e.doctors.filter((d) => d.active)
                const prices = [...new Set(active.map((d) => Number(d.price)))]
                return (
                  <tr key={e.id} className={e.active ? '' : 'is-off'}>
                    <td>
                      <strong>{e.name}</strong>
                      <div className="muted small">
                        {formatDuration(e.durationMinutes)}
                        {!e.active && ` · ${t("yashirilgan")}`}
                      </div>
                    </td>
                    <td className="nowrap">
                      {prices.length > 1
                        ? `${formatMoney(Math.min(...prices))} – ${formatMoney(Math.max(...prices))}`
                        : formatMoney(prices[0] ?? e.price)}
                    </td>
                    <td>
                      {active.length === 0 ? (
                        <span className="muted small">{t("Hech kim ulanmagan")}</span>
                      ) : (
                        <div className="doctor-chips">
                          {active.map((d) => <span key={d.serviceId} className="chip">{d.doctorName}</span>)}
                        </div>
                      )}
                    </td>
                    <td className="table-actions">
                      <button type="button" className="btn btn-ghost btn-sm" onClick={() => setEditing(e)}>
                        {t("Tahrirlash")}
                      </button>
                      <button type="button" className="btn btn-ghost btn-sm" onClick={() => toggle(e)}>
                        {e.active ? t("Yashirish") : t("Ko'rsatish")}
                      </button>
                      {e.doctors.length === 0 && (
                        <button type="button" className="btn btn-ghost btn-sm" onClick={() => setToDelete(e)}>
                          {t("O'chirish")}
                        </button>
                      )}
                    </td>
                  </tr>
                )
              })}
            </tbody>
          </table>
        </div>
      )}

      {editing && (
        <CatalogDialog
          entry={editing === 'new' ? null : editing}
          doctors={doctors}
          onClose={() => setEditing(null)}
          onSaved={(saved, isNew) => {
            setEditing(null)
            setNotice(isNew ? t("\"{0}\" xizmati yaratildi", { 0: saved.name }) : t("\"{0}\" saqlandi", { 0: saved.name }))
            reload()
          }}
        />
      )}
      {toDelete && (
        <ConfirmDialog
          title={t("Xizmatni o'chirish")}
          confirmText={t("O'chirish")}
          danger
          onClose={() => setToDelete(null)}
          onConfirm={async () => {
            await adminApi.deleteCatalogService(toDelete.id)
            reload()
          }}
        >
          {t("\"{0}\" katalogdan o'chiriladi. U hech bir shifokorga ulanmagan.", { 0: toDelete.name })}
        </ConfirmDialog>
      )}
    </div>
  )
}

function CatalogDialog({ entry, doctors, onClose, onSaved }) {
  const isNew = !entry
  const [form, setForm] = useState(() => ({
    name: entry?.name ?? '',
    durationMinutes: entry?.durationMinutes ?? 30,
    price: entry ? Number(entry.price) : '',
    applyPrice: false,
  }))
  const [selected, setSelected] = useState(() => new Set((entry?.doctors ?? []).filter((d) => d.active).map((d) => d.doctorId)))
  const [filter, setFilter] = useState('')
  const [error, setError] = useState(null)
  const [fieldErrors, setFieldErrors] = useState({})
  const [busy, setBusy] = useState(false)

  const onChange = (e) => setForm({ ...form, [e.target.name]: e.target.type === 'checkbox' ? e.target.checked : e.target.value })
  const toggle = (id) => {
    const next = new Set(selected)
    if (next.has(id)) next.delete(id)
    else next.add(id)
    setSelected(next)
  }
  // Shifokorda narx boshqacha bo'lsa, ro'yxatda ko'rsatiladi
  const priceOf = Object.fromEntries((entry?.doctors ?? []).map((d) => [d.doctorId, d.price]))
  const shown = doctors.filter((d) => {
    const text = filter.trim().toLowerCase()
    return !text || d.fullName.toLowerCase().includes(text) || specialtyName(d).toLowerCase().includes(text)
  })

  const save = async (e) => {
    e.preventDefault()
    setBusy(true)
    setError(null)
    setFieldErrors({})
    const payload = { name: form.name, durationMinutes: Number(form.durationMinutes), price: Number(form.price) }
    try {
      let saved
      if (isNew) {
        saved = await adminApi.createCatalogService({ ...payload, doctorIds: [...selected] })
      } else {
        await adminApi.updateCatalogService(entry.id, { ...payload, applyPrice: form.applyPrice })
        saved = await adminApi.setCatalogDoctors(entry.id, [...selected])
      }
      onSaved(saved, isNew)
    } catch (err) {
      setError(err.message)
      setFieldErrors(err.fieldErrors ?? {})
      setBusy(false)
    }
  }

  return (
    <Modal title={isNew ? t("Yangi xizmat") : t("{0}: tahrirlash", { 0: entry.name })} onClose={onClose}>
      <form className="stack" onSubmit={save} noValidate>
        <Alert>{error}</Alert>
        <div className="form-grid">
          <Field label={t("Nomi")} name="name" placeholder={t("Masalan, EKG")} value={form.name} onChange={onChange}
            error={fieldErrors.name} className="span-2" />
          <Field label={t("Davomiyligi (daqiqa)")} name="durationMinutes" type="number" min={5} max={480} step={5}
            value={form.durationMinutes} onChange={onChange} error={fieldErrors.durationMinutes} />
          <Field label={t("Narxi (so'm)")} name="price" type="number" min={0} step={1000} value={form.price}
            onChange={onChange} error={fieldErrors.price} />
        </div>
        {!isNew && (
          <label className="checkbox">
            <input type="checkbox" name="applyPrice" checked={form.applyPrice} onChange={onChange} />
            {t("Yangi narxni hamma ulangan shifokorlarga qo'yish")}
          </label>
        )}

        <div className="stack-sm">
          <strong>{t("Bu xizmatni ko'rsatadigan shifokorlar")}</strong>
          {doctors.length > 8 && (
            <Field label={t("Shifokorni qidirish")} name="doctorFilter" type="search" value={filter}
              onChange={(e) => setFilter(e.target.value)} />
          )}
          <ul className="perm-list doctor-pick">
            {shown.map((d) => (
              <li key={d.id}>
                <label className="checkbox">
                  <input type="checkbox" checked={selected.has(d.id)} onChange={() => toggle(d.id)} />
                  <span>
                    <strong>{d.fullName}</strong>
                    <span className="perm-hint">
                      {t(specialtyName(d))}
                      {priceOf[d.id] != null && Number(priceOf[d.id]) !== Number(form.price) && ` · ${formatMoney(priceOf[d.id])}`}
                    </span>
                  </span>
                </label>
              </li>
            ))}
          </ul>
          <p className="muted small">
            {t("Belgini olib tashlasangiz, xizmat shu shifokorda yashiriladi: eski qabullar va paketlar saqlanadi.")}
          </p>
        </div>

        <div className="modal-actions">
          <button type="button" className="btn btn-ghost" onClick={onClose}>{t("Bekor qilish")}</button>
          <button type="submit" className="btn btn-primary" disabled={busy || !form.name.trim() || form.price === ''}>
            {busy ? t("Saqlanmoqda") : isNew ? t("Yaratish") : t("Saqlash")}
          </button>
        </div>
      </form>
    </Modal>
  )
}

/** Backend mutaxassislikni obyekt ({ id, name }) ko'rinishida qaytaradi. */
function specialtyName(doctor) {
  const s = doctor.specialty
  return typeof s === 'string' ? s : s?.name ?? ''
}
