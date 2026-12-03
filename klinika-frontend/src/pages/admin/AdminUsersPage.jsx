import { useEffect, useState } from 'react'
import { adminApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Pagination from '../../components/Pagination.jsx'
import Loading from '../../components/Loading.jsx'
import Alert from '../../components/Alert.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import Field from '../../components/Field.jsx'
import ConfirmDialog from '../../components/ConfirmDialog.jsx'
import Modal from '../../components/Modal.jsx'
import { formatDayMonth } from '../../utils/format.js'
import { t } from '../../i18n/index.js'
import { useAuth } from '../../auth/AuthContext.jsx'
import { StaffForm } from './StaffForm.jsx'
import { PermissionsDialog } from './PermissionsDialog.jsx'

// create: shu yerda qo'shiladi; block: shu yerda bloklanadi (shifokor "Shifokorlar" sahifasida faolsizlantiriladi)
const TABS = [
  { role: 'PATIENT', label: t("Bemorlar"), one: t("Bemor"), block: true },
  { role: 'RECEPTIONIST', label: t("Registratorlar"), one: t("Registrator"), create: true, block: true, perms: true },
  { role: 'LABORANT', label: t("Laborantlar"), one: t("Laborant"), create: true, block: true, perms: true },
  { role: 'DOCTOR', label: t("Shifokorlar"), one: t("Shifokor"), perms: true },
  { role: 'ADMIN', label: t("Adminlar"), one: t("Admin") },
]

/** Emaili yo'q bemorlarga registratura ichki manzil beradi: uni ko'rsatmaymiz. */
const shownEmail = (email) => (email.endsWith('@baxamed.local') ? t("Emaili yo'q") : email)

export default function AdminUsersPage() {
  const { user: me } = useAuth()
  const [role, setRole] = useState('PATIENT')
  const [permsFor, setPermsFor] = useState(null)
  const [confirm, setConfirm] = useState(null) // { type: '2fa' | 'logout' | 'temp', user }
  const [issued, setIssued] = useState(null) // { user, password }: vaqtinchalik parol faqat shu oynada bir marta ko'rinadi
  const [search, setSearch] = useState('')
  const [q, setQ] = useState('')
  const [page, setPage] = useState(0)
  const [toBlock, setToBlock] = useState(null)
  const [creating, setCreating] = useState(false)
  const [notice, setNotice] = useState(null)
  const [actionError, setActionError] = useState(null)
  const { data, error, loading, reload } = useLoad(() => adminApi.users({ role, q, page, size: 20 }), [role, q, page], 'admin:users')
  const tab = TABS.find((x) => x.role === role)
  const isPatients = role === 'PATIENT'

  useEffect(() => {
    const timer = setTimeout(() => {
      setQ(search.trim())
      setPage(0)
    }, 300)
    return () => clearTimeout(timer)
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
      setNotice(t("{0} blokdan chiqarildi", { 0: u.fullName }))
      reload()
    } catch (err) {
      setActionError(err.message)
    }
  }

  return (
    <div className="container page">
      <div className="page-head">
        <h1>{t("Foydalanuvchilar")}</h1>
        {tab.create && (
          <button type="button" className="btn btn-primary" onClick={() => setCreating(true)}>
            {t("{0} qo'shish", { 0: tab.one })}
          </button>
        )}
      </div>

      <div className="tabs" role="tablist">
        {TABS.map((x) => (
          <button key={x.role} type="button" role="tab" aria-selected={role === x.role}
            className={`tab${role === x.role ? ' is-active' : ''}`} onClick={() => switchTab(x.role)}>
            {x.label}
          </button>
        ))}
      </div>

      <div className="filters">
        <Field label={t("Ism, email yoki telefon")} name="search" type="search" value={search}
          onChange={(e) => setSearch(e.target.value)} />
      </div>

      <Alert tone="success" onClose={() => setNotice(null)}>{notice}</Alert>
      <Alert onClose={() => setActionError(null)}>{actionError}</Alert>
      <Alert>{error?.message}</Alert>

      {loading && !data ? (
        <Loading />
      ) : data?.content.length === 0 ? (
        <EmptyState title={t("{0} topilmadi", { 0: tab.label })} />
      ) : (
        <div className={`table-wrap${loading ? ' is-refreshing' : ''}`}>
          <table className="table">
            <thead>
              <tr>
                <th>{tab.one}</th>
                <th>{t("Telefon")}</th>
                <th>{t("Qo'shilgan")}</th>
                <th>{t("Holat")}</th>
                {!isPatients && <th>{t("Himoya")}</th>}
                <th><span className="visually-hidden">{t("Amallar")}</span></th>
              </tr>
            </thead>
            <tbody>
              {data?.content.map((u) => (
                <tr key={u.id} className={u.enabled ? '' : 'is-off'}>
                  <td>
                    {u.fullName}
                    {u.demo && <> <span className="badge badge-pending">{t("Demo")}</span></>}
                    <div className="muted small">{shownEmail(u.email)}</div>
                    {u.mustChangePassword && <div className="small">{t("Vaqtinchalik parol berilgan, hali almashtirilmagan")}</div>}
                  </td>
                  <td>{u.phone ?? '—'}</td>
                  <td>{formatDayMonth(u.createdAt)}</td>
                  <td>{u.enabled ? t("Faol") : <span className="badge badge-danger">{t("Bloklangan")}</span>}</td>
                  {!isPatients && (
                    <td>
                      {u.twoFactorEnabled
                        ? <span className="badge badge-confirmed" title={t("Ikki bosqichli kirish yoqilgan")}>2FA</span>
                        : <span className="muted small">{t("Faqat parol")}</span>}
                      {u.customPermissions && <div><span className="badge badge-pending">{t("Maxsus ruxsatlar")}</span></div>}
                    </td>
                  )}
                  <td className="table-actions">
                    {tab.perms && (
                      <button type="button" className="btn btn-ghost btn-sm" onClick={() => setPermsFor(u)}>
                        {t("Ruxsatlar")}
                      </button>
                    )}
                    {u.twoFactorEnabled && u.id !== me.id && (
                      <button type="button" className="btn btn-ghost btn-sm" onClick={() => setConfirm({ type: '2fa', user: u })}>
                        {t("2FA'ni o'chirish")}
                      </button>
                    )}
                    {u.id !== me.id && u.role !== 'ADMIN' && !u.demo && (
                      <button type="button" className="btn btn-ghost btn-sm" onClick={() => setConfirm({ type: 'temp', user: u })}>
                        {t("Vaqtinchalik parol")}
                      </button>
                    )}
                    {u.id !== me.id && (
                      <button type="button" className="btn btn-ghost btn-sm" onClick={() => setConfirm({ type: 'logout', user: u })}>
                        {t("Seanslarni yopish")}
                      </button>
                    )}
                    {!tab.block ? null : u.enabled ? (
                      <button type="button" className="btn btn-ghost btn-sm text-danger" onClick={() => setToBlock(u)}>
                        {t("Bloklash")}
                      </button>
                    ) : (
                      <button type="button" className="btn btn-ghost btn-sm" onClick={() => unblock(u)}>
                        {t("Blokdan chiqarish")}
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

      {permsFor && (
        <PermissionsDialog
          user={permsFor}
          onClose={() => setPermsFor(null)}
          onSaved={(custom) => {
            setPermsFor(null)
            setNotice(custom ? t("{0}: ruxsatlar saqlandi", { 0: permsFor.fullName }) : t("{0}: ruxsatlar standartga qaytarildi", { 0: permsFor.fullName }))
            reload()
          }}
        />
      )}

      {confirm && (
        <ConfirmDialog
          title={confirm.type === '2fa' ? t("Ikki bosqichli kirishni o'chirish")
            : confirm.type === 'temp' ? t("Vaqtinchalik parol berish") : t("Barcha seanslarni yopish")}
          confirmText={confirm.type === '2fa' ? t("O'chirish") : confirm.type === 'temp' ? t("Parol yaratish") : t("Yopish")}
          danger={confirm.type !== 'temp'}
          onClose={() => setConfirm(null)}
          onConfirm={async () => {
            if (confirm.type === 'temp') {
              const res = await adminApi.tempPassword(confirm.user.id)
              setIssued({ user: confirm.user, password: res.password })
            } else if (confirm.type === '2fa') {
              await adminApi.resetTwoFactor(confirm.user.id)
              setNotice(t("{0}: ikki bosqichli kirish o'chirildi. Xodim uni profilida qaytadan yoqishi kerak.", { 0: confirm.user.fullName }))
            } else {
              await adminApi.logoutUserEverywhere(confirm.user.id)
              setNotice(t("{0}: barcha qurilmalardan chiqarildi", { 0: confirm.user.fullName }))
            }
            reload()
          }}
        >
          {confirm.type === 'temp'
            ? t("{0} parolini unutganmi? Parollar shifrlangan holda saqlanadi, ularni hech kim, admin ham ko'ra olmaydi. Shuning uchun yangi vaqtinchalik parol yaratiladi: eski parol va ochiq seanslar darhol ishlamay qoladi, u birinchi kirishda o'z parolini qo'yadi. Avval bu haqiqatan o'sha odam ekaniga ishonch hosil qiling.", { 0: confirm.user.fullName })
            : confirm.type === '2fa'
            ? t("Faqat xodim telefonini yo'qotgan bo'lsa va bu haqiqatan u ekaniga ishonch hosil qilgan bo'lsangiz. Keyin u faqat parol bilan kiradi.")
            : t("{0} barcha qurilmalarda tizimdan chiqariladi. Akkaunt o'g'irlangan deb gumon qilsangiz, ishlating.", { 0: confirm.user.fullName })}
        </ConfirmDialog>
      )}

      {creating && (
        <StaffForm
          role={role}
          one={tab.one}
          onClose={() => setCreating(false)}
          onSaved={(u) => {
            setCreating(false)
            setNotice(t("{0} {1} sifatida qo'shildi", { 0: u.fullName, 1: tab.one.toLowerCase() }))
            reload()
          }}
        />
      )}

      {issued && <TempPasswordDialog issued={issued} onClose={() => setIssued(null)} />}

      {toBlock && (
        <ConfirmDialog
          title={t("{0}ni bloklash", { 0: tab.one })}
          confirmText={t("Bloklash")}
          danger
          onClose={() => setToBlock(null)}
          onConfirm={async () => {
            await adminApi.blockUser(toBlock.id)
            setNotice(t("{0} bloklandi", { 0: toBlock.fullName }))
            reload()
          }}
        >
          {t("{0} tizimga kira olmaydi va hozir ochiq turgan sessiyasi ham darhol to'xtaydi.{1} Keyinroq blokdan chiqarish mumkin.", { 0: toBlock.fullName, 1: isPatients && ` ${t("Uning kelgusi barcha qabullari bekor qilinadi.")}` })}
        </ConfirmDialog>
      )}
    </div>
  )
}

/** Vaqtinchalik parol: faqat shu oynada bir marta ko'rinadi (yopilgach qayta ko'rib bo'lmaydi). */
function TempPasswordDialog({ issued, onClose }) {
  const [copied, setCopied] = useState(false)
  const copy = async () => {
    try {
      await navigator.clipboard.writeText(issued.password)
      setCopied(true)
    } catch {
      setCopied(false)
    }
  }
  return (
    <Modal title={t("Vaqtinchalik parol")} onClose={onClose}
      footer={<button type="button" className="btn btn-primary" onClick={onClose}>{t("Tayyor")}</button>}>
      <div className="stack">
        <p>{t("{0} uchun yangi parol:", { 0: issued.user.fullName })}</p>
        <div className="temp-password">
          <code>{issued.password}</code>
          <button type="button" className="btn btn-ghost btn-sm" onClick={copy}>{copied ? t("Nusxalandi") : t("Nusxalash")}</button>
        </div>
        <p className="muted small">{t("Kirish uchun: {0}", { 0: issued.user.email })}</p>
        <Alert tone="info">{t("Parolni faqat o'sha odamga, shaxsan yoki telefonda ayting. Bu oyna yopilgach, parolni qayta ko'rib bo'lmaydi. Birinchi kirishda u o'z parolini qo'yadi.")}</Alert>
      </div>
    </Modal>
  )
}
