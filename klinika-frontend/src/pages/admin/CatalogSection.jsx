import { useState } from 'react'
import { useLoad } from '../../hooks/useLoad.js'
import Loading from '../../components/Loading.jsx'
import Alert from '../../components/Alert.jsx'
import ConfirmDialog from '../../components/ConfirmDialog.jsx'
import { t } from '../../i18n/index.js'

/**
 * Oddiy ma'lumotnomani boshqarish: ro'yxat, qo'shish, tahrirlash, o'chirish.
 * Mutaxassisliklar va xonalar uchun bir xil komponent ishlatiladi.
 * api: { list(), create(item), update(id, item), remove(id) }; item: { name, description? }.
 */
export default function CatalogSection({ title, itemName, placeholder, descriptionPlaceholder, deleteHint, api }) {
  const withDescription = !!descriptionPlaceholder
  const { data, error, loading, reload } = useLoad(() => api.list(), [])
  const [draft, setDraft] = useState({ name: '', description: '' })
  const [editing, setEditing] = useState(null) // { id, name, description }
  const [toDelete, setToDelete] = useState(null)
  const [message, setMessage] = useState(null)
  const id = title.toLowerCase().replace(/[^a-z]/g, '')

  const run = async (fn, successText) => {
    setMessage(null)
    try {
      await fn()
      setMessage({ tone: 'success', text: successText })
      reload()
      return true
    } catch (err) {
      setMessage({ tone: 'error', text: err.fieldErrors ? Object.values(err.fieldErrors)[0] : err.message })
      return false
    }
  }

  const clean = (item) => ({ name: item.name.trim(), description: item.description?.trim() || null })

  const add = async (e) => {
    e.preventDefault()
    if (!draft.name.trim()) return
    if (await run(() => api.create(clean(draft)), t("\"{0}\" qo'shildi", { 0: draft.name.trim() }))) setDraft({ name: '', description: '' })
  }

  const saveEdit = async (e) => {
    e.preventDefault()
    if (!editing.name.trim()) return
    if (await run(() => api.update(editing.id, clean(editing)), t("O'zgarish saqlandi"))) setEditing(null)
  }

  return (
    <section className="catalog">
      <h2>{title}</h2>

      <form className="inline-form" onSubmit={add}>
        <label htmlFor={`${id}-new`} className="visually-hidden">{t("Yangi {0} nomi", { 0: itemName })}</label>
        <input id={`${id}-new`} placeholder={placeholder} value={draft.name}
          onChange={(e) => setDraft({ ...draft, name: e.target.value })} />
        {withDescription && (
          <>
            <label htmlFor={`${id}-new-desc`} className="visually-hidden">{t("Izoh")}</label>
            <input id={`${id}-new-desc`} placeholder={descriptionPlaceholder} value={draft.description}
              onChange={(e) => setDraft({ ...draft, description: e.target.value })} />
          </>
        )}
        <button type="submit" className="btn btn-primary" disabled={!draft.name.trim()}>
          {t("Qo'shish")}
        </button>
      </form>

      {message && <Alert tone={message.tone} onClose={() => setMessage(null)}>{message.text}</Alert>}
      <Alert>{error?.message}</Alert>

      {loading && !data ? (
        <Loading />
      ) : data?.length === 0 ? (
        <p className="muted">{t("Hali hech narsa qo'shilmagan.")}</p>
      ) : (
        <ul className="plain-list panel">
          {data?.map((item) => (
            <li key={item.id} className="plain-row">
              {editing?.id === item.id ? (
                <form className="inline-form grow" onSubmit={saveEdit}>
                  <label htmlFor={`${id}-edit`} className="visually-hidden">{t("Nomi")}</label>
                  <input id={`${id}-edit`} value={editing.name} autoFocus
                    onChange={(e) => setEditing({ ...editing, name: e.target.value })} />
                  {withDescription && (
                    <>
                      <label htmlFor={`${id}-edit-desc`} className="visually-hidden">{t("Izoh")}</label>
                      <input id={`${id}-edit-desc`} placeholder={descriptionPlaceholder} value={editing.description ?? ''}
                        onChange={(e) => setEditing({ ...editing, description: e.target.value })} />
                    </>
                  )}
                  <button type="submit" className="btn btn-primary btn-sm">{t("Saqlash")}</button>
                  <button type="button" className="btn btn-ghost btn-sm" onClick={() => setEditing(null)}>{t("Ortga")}</button>
                </form>
              ) : (
                <>
                  <span className="grow">
                    {item.name}
                    {item.description && <span className="muted">, {item.description}</span>}
                  </span>
                  <button type="button" className="btn btn-ghost btn-sm" onClick={() => setEditing({ ...item })}>
                    {t("Tahrirlash")}
                  </button>
                  <button type="button" className="btn btn-ghost btn-sm text-danger" onClick={() => setToDelete(item)}>
                    {t("O'chirish")}
                  </button>
                </>
              )}
            </li>
          ))}
        </ul>
      )}

      {toDelete && (
        <ConfirmDialog
          title={t("\"{0}\" ni o'chirish", { 0: toDelete.name })}
          confirmText={t("O'chirish")}
          danger
          onClose={() => setToDelete(null)}
          onConfirm={async () => {
            await api.remove(toDelete.id)
            setMessage({ tone: 'success', text: t("\"{0}\" o'chirildi", { 0: toDelete.name }) })
            reload()
          }}
        >
          {deleteHint}
        </ConfirmDialog>
      )}
    </section>
  )
}
