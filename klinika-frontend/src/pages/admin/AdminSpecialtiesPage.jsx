import { useState } from 'react'
import { specialtyApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Loading from '../../components/Loading.jsx'
import Alert from '../../components/Alert.jsx'
import ConfirmDialog from '../../components/ConfirmDialog.jsx'

export default function AdminSpecialtiesPage() {
  const { data, error, loading, reload } = useLoad(() => specialtyApi.list(), [])
  const [newName, setNewName] = useState('')
  const [editId, setEditId] = useState(null)
  const [editName, setEditName] = useState('')
  const [toDelete, setToDelete] = useState(null)
  const [message, setMessage] = useState(null)

  const run = async (fn, successText) => {
    setMessage(null)
    try {
      await fn()
      setMessage({ tone: 'success', text: successText })
      reload()
      return true
    } catch (err) {
      setMessage({ tone: 'error', text: err.message })
      return false
    }
  }

  const add = async (e) => {
    e.preventDefault()
    const name = newName.trim()
    if (!name) return
    if (await run(() => specialtyApi.create(name), `"${name}" qo'shildi`)) setNewName('')
  }

  const saveEdit = async (id) => {
    const name = editName.trim()
    if (!name) return
    if (await run(() => specialtyApi.update(id, name), "O'zgarish saqlandi")) setEditId(null)
  }

  return (
    <div className="container page narrow">
      <h1>Mutaxassisliklar</h1>

      <form className="inline-form" onSubmit={add}>
        <label htmlFor="new-specialty" className="visually-hidden">
          Yangi mutaxassislik nomi
        </label>
        <input id="new-specialty" placeholder="Masalan, Urolog" value={newName} onChange={(e) => setNewName(e.target.value)} />
        <button type="submit" className="btn btn-primary" disabled={!newName.trim()}>
          Qo'shish
        </button>
      </form>

      {message && <Alert tone={message.tone} onClose={() => setMessage(null)}>{message.text}</Alert>}
      <Alert>{error?.message}</Alert>

      {loading && !data ? (
        <Loading />
      ) : (
        <ul className="plain-list panel">
          {data?.map((s) => (
            <li key={s.id} className="plain-row">
              {editId === s.id ? (
                <form className="inline-form grow" onSubmit={(e) => { e.preventDefault(); saveEdit(s.id) }}>
                  <label htmlFor={`edit-${s.id}`} className="visually-hidden">Yangi nom</label>
                  <input id={`edit-${s.id}`} value={editName} onChange={(e) => setEditName(e.target.value)} autoFocus />
                  <button type="submit" className="btn btn-primary btn-sm">Saqlash</button>
                  <button type="button" className="btn btn-ghost btn-sm" onClick={() => setEditId(null)}>Ortga</button>
                </form>
              ) : (
                <>
                  <span className="grow">{s.name}</span>
                  <button type="button" className="btn btn-ghost btn-sm"
                    onClick={() => { setEditId(s.id); setEditName(s.name) }}>
                    Tahrirlash
                  </button>
                  <button type="button" className="btn btn-ghost btn-sm text-danger" onClick={() => setToDelete(s)}>
                    O'chirish
                  </button>
                </>
              )}
            </li>
          ))}
        </ul>
      )}

      {toDelete && (
        <ConfirmDialog
          title="Mutaxassislikni o'chirish"
          confirmText="O'chirish"
          danger
          onClose={() => setToDelete(null)}
          onConfirm={async () => {
            await specialtyApi.remove(toDelete.id)
            setMessage({ tone: 'success', text: `"${toDelete.name}" o'chirildi` })
            reload()
          }}
        >
          "{toDelete.name}" o'chiriladi. Unga biriktirilgan shifokorlar bo'lsa, tizim o'chirishga ruxsat bermaydi.
        </ConfirmDialog>
      )}
    </div>
  )
}
