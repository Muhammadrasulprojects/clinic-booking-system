import { useEffect, useState } from 'react'
import { adminApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Pagination from '../../components/Pagination.jsx'
import Loading from '../../components/Loading.jsx'
import Alert from '../../components/Alert.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import Field from '../../components/Field.jsx'
import Modal from '../../components/Modal.jsx'
import ConfirmDialog from '../../components/ConfirmDialog.jsx'
import { formatDayMonth } from '../../utils/format.js'

const TABS = [
  { role: 'PATIENT', label: 'Bemorlar', one: 'Bemor' },
  { role: 'RECEPTIONIST', label: 'Registratorlar', one: 'Registrator' },
  { role: 'LABORANT', label: 'Laborantlar', one: 'Laborant' },
]

/** Emaili yo'q bemorlarga registratura ichki manzil beradi: uni ko'rsatmaymiz. */
const shownEmail = (email) => (email.endsWith('@baxamed.local') ? 'Emaili yo\'q' : email)

export default function AdminUsersPage() {
  const [role, setRole] = useState('PATIENT')
  const [search, setSearch] = useState('')
  const [q, setQ] = useState('')
  const [page, setPage] = useState(0)
  const [toBlock, setToBlock] = useState(null)
  const [creating, setCreating] = useState(false)
  const [notice, setNotice] = useState(null)
  const [actionError, setActionError] = useState(null)
  const { data, error, loading, reload } = useLoad(() => adminApi.users({ role, q, page, size: 20 }), [role, q, page])
  const tab = TABS.find((t) => t.role === role)
  const isPatients = role === 'PATIENT'

  useEffect(() => {
    const t = setTimeout(() => {
      setQ(search.trim())
      setPage(0)
    }, 300)
    return () => clearTimeout(t)
  }, [search])

  const switchTab = (next) => {
    setRole(next)
    setPage(0)
    setNotice(null)
  }

  const unblock = async (u) => {
    setActionError(null)
    try {
      await adminApi.unblockUser(u.id)
      setNotice(`${u.fullName} blokdan chiqarildi`)
      reload()
    } catch (err) {
      setActionError(err.message)
    }
  }

  return (
    <div className="container page">
      <div className="page-head">
        <h1>Foydalanuvchilar</h1>
        {!isPatients && (
          <button type="button" className="btn btn-primary" onClick={() => setCreating(true)}>
            {tab.one} qo'shish
          </button>
        )}
      </div>

      <div className="tabs" role="tablist">
        {TABS.map((t) => (
          <button key={t.role} type="button" role="tab" aria-selected={role === t.role}
            className={`tab${role === t.role ? ' is-active' : ''}`} onClick={() => switchTab(t.role)}>
            {t.label}
          </button>
        ))}
      </div>

      <div className="filters">
        <Field label="Ism, email yoki telefon" name="search" type="search" value={search}
          onChange={(e) => setSearch(e.target.value)} />
      </div>

      <Alert tone="success" onClose={() => setNotice(null)}>{notice}</Alert>
      <Alert onClose={() => setActionError(null)}>{actionError}</Alert>
      <Alert>{error?.message}</Alert>

      {loading && !data ? (
        <Loading />
      ) : data?.content.length === 0 ? (
        <EmptyState title={`${tab.label} topilmadi`} />
      ) : (
        <div className={`table-wrap${loading ? ' is-refreshing' : ''}`}>
          <table className="table">
            <thead>
              <tr>
                <th>{tab.one}</th>
                <th>Telefon</th>
                <th>Qo'shilgan</th>
                <th>Holat</th>
                <th><span className="visually-hidden">Amallar</span></th>
              </tr>
            </thead>
            <tbody>
              {data?.content.map((u) => (
                <tr key={u.id} className={u.enabled ? '' : 'is-off'}>
                  <td>
                    {u.fullName}
                    <div className="muted small">{shownEmail(u.email)}</div>
                  </td>
                  <td>{u.phone ?? '—'}</td>
                  <td>{formatDayMonth(u.createdAt)}</td>
                  <td>{u.enabled ? 'Faol' : <span className="badge badge-danger">Bloklangan</span>}</td>
                  <td className="table-actions">
                    {u.enabled ? (
                      <button type="button" className="btn btn-ghost btn-sm text-danger" onClick={() => setToBlock(u)}>
                        Bloklash
                      </button>
                    ) : (
                      <button type="button" className="btn btn-ghost btn-sm" onClick={() => unblock(u)}>
                        Blokdan chiqarish
                      </button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {data && <Pagination page={data.page} totalPages={data.totalPages} onChange={setPage} />}

      {creating && (
        <StaffForm
          role={role}
          one={tab.one}
          onClose={() => setCreating(false)}
          onSaved={(u) => {
            setCreating(false)
            setNotice(`${u.fullName} ${tab.one.toLowerCase()} sifatida qo'shildi`)
            reload()
          }}
        />
      )}

      {toBlock && (
        <ConfirmDialog
          title={`${tab.one}ni bloklash`}
          confirmText="Bloklash"
          danger
          onClose={() => setToBlock(null)}
          onConfirm={async () => {
            await adminApi.blockUser(toBlock.id)
            setNotice(`${toBlock.fullName} bloklandi`)
            reload()
          }}
        >
          {toBlock.fullName} tizimga kira olmaydi va hozir ochiq turgan sessiyasi ham darhol to'xtaydi.
          {isPatients && ' Uning kelgusi barcha qabullari bekor qilinadi.'} Keyinroq blokdan chiqarish mumkin.
        </ConfirmDialog>
      )}
    </div>
  )
}

function StaffForm({ role, one, onClose, onSaved }) {
  const [form, setForm] = useState({ fullName: '', email: '', phone: '', password: '' })
  const [error, setError] = useState(null)
  const [fieldErrors, setFieldErrors] = useState({})
  const [busy, setBusy] = useState(false)
  const onChange = (e) => setForm({ ...form, [e.target.name]: e.target.value })

  const submit = async (e) => {
    e.preventDefault()
    setBusy(true)
    setError(null)
    setFieldErrors({})
    try {
      const create = role === 'LABORANT' ? adminApi.createLaborant : adminApi.createReceptionist
      onSaved(await create({ ...form, phone: form.phone || null }))
    } catch (err) {
      setError(err.message)
      setFieldErrors(err.fieldErrors ?? {})
      setBusy(false)
    }
  }

  return (
    <Modal
      title={`Yangi ${one.toLowerCase()}`}
      onClose={onClose}
      footer={
        <>
          <button type="button" className="btn btn-ghost" onClick={onClose}>
            Ortga
          </button>
          <button type="submit" form="staff-form" className="btn btn-primary" disabled={busy}>
            {busy ? 'Saqlanmoqda' : `${one}ni qo'shish`}
          </button>
        </>
      }
    >
      <form id="staff-form" className="form-grid" onSubmit={submit} noValidate>
        <Alert>{error}</Alert>
        <Field label="Ism va familiya" name="fullName" value={form.fullName} onChange={onChange} error={fieldErrors.fullName} />
        <Field label="Telefon" name="phone" type="tel" value={form.phone} onChange={onChange} error={fieldErrors.phone} />
        <Field label="Email (login)" name="email" type="email" value={form.email} onChange={onChange} error={fieldErrors.email} />
        <Field label="Boshlang'ich parol" name="password" type="text" value={form.password} onChange={onChange}
          error={fieldErrors.password} hint="Kamida 8 ta belgi" />
      </form>
    </Modal>
  )
}
