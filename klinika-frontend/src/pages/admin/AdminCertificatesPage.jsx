import { useEffect, useState } from 'react'
import { adminApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Pagination from '../../components/Pagination.jsx'
import Loading from '../../components/Loading.jsx'
import Alert from '../../components/Alert.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import Field from '../../components/Field.jsx'
import Modal from '../../components/Modal.jsx'
import PatientLink from '../../components/PatientLink.jsx'
import CertificateCard, { certState } from '../../components/CertificateCard.jsx'
import { formatDate } from '../../utils/format.js'
import { t } from '../../i18n/index.js'

const STATE_LABEL = {
  VALID: () => t("Kuchda"),
  UPCOMING: () => t("Hali boshlanmagan"),
  EXPIRED: () => t("Muddati tugagan"),
  REVOKED: () => t("Bekor qilingan"),
}
const STATE_TONE = { VALID: 'done', UPCOMING: 'pending', EXPIRED: 'muted', REVOKED: 'danger' }

/**
 * Admin (16.11): klinikada berilgan barcha ma'lumotnomalar. Qatorni bossangiz — to'liq karta (holat, muddat,
 * matn, QR), PDF va bekor qilish (sababi bilan, jurnalga yoziladi).
 */
export default function AdminCertificatesPage() {
  const [q, setQ] = useState('')
  const [needle, setNeedle] = useState('')
  const [state, setState] = useState('')
  const [page, setPage] = useState(0)
  const [open, setOpen] = useState(null)
  const [revoking, setRevoking] = useState(null)
  const [actionError, setActionError] = useState(null)
  const [notice, setNotice] = useState(null)

  useEffect(() => {
    const timer = setTimeout(() => { setNeedle(q.trim()); setPage(0) }, 300)
    return () => clearTimeout(timer)
  }, [q])

  const { data, error, loading, reload } = useLoad(
    () => adminApi.certificates({ q: needle || undefined, state: state || undefined, page }),
    [needle, state, page], 'admin:certificates',
  )

  const download = async (c) => {
    setActionError(null)
    try {
      await adminApi.certificatePdf(c)
    } catch (err) {
      setActionError(err.message)
    }
  }

  const revoke = async (e) => {
    e.preventDefault()
    setActionError(null)
    try {
      await adminApi.revokeCertificate(revoking.id, revoking.reason.trim())
      setNotice(t("{0} ma'lumotnomasi bekor qilindi", { 0: revoking.number }))
      setRevoking(null)
      setOpen(null)
      reload()
    } catch (err) {
      setActionError(err.message)
    }
  }

  return (
    <div className="container page">
      <div className="page-head">
        <h1>{t("Ma'lumotnomalar")}</h1>
        {data && <p className="muted">{t("{0} ta yozuv", { 0: data.totalElements })}</p>}
      </div>

      <div className="filters">
        <Field label={t("Qidirish")} name="q" type="search" value={q} placeholder={t("Raqam, bemor, shifokor yoki turi")}
          onChange={(e) => setQ(e.target.value)} />
        <Field label={t("Holat")} name="state" as="select" value={state} onChange={(e) => { setState(e.target.value); setPage(0) }}>
          <option value="">{t("Barchasi")}</option>
          <option value="ACTIVE">{t("Bekor qilinmagan")}</option>
          <option value="REVOKED">{t("Bekor qilingan")}</option>
        </Field>
      </div>

      <Alert tone="success" onClose={() => setNotice(null)}>{notice}</Alert>
      <Alert onClose={() => setActionError(null)}>{actionError}</Alert>
      <Alert>{error?.message}</Alert>
      {loading && !data ? <Loading /> : data?.content.length === 0 ? (
        <EmptyState title={needle || state ? t("Hech narsa topilmadi") : t("Ma'lumotnomalar yo'q")} />
      ) : (
        <div className={`table-wrap${loading ? ' is-refreshing' : ''}`}>
          <table className="table">
            <thead>
              <tr>
                <th>{t("Raqami")}</th>
                <th>{t("Hujjat")}</th>
                <th>{t("Bemor")}</th>
                <th>{t("Shifokor")}</th>
                <th>{t("Holat")}</th>
              </tr>
            </thead>
            <tbody>
              {data?.content.map((c) => {
                const st = certState(c)
                return (
                  <tr key={c.id}>
                    <td>
                      <button type="button" className="cert-open" onClick={() => setOpen(c)}>
                        <strong>{c.number}</strong>
                        <span className="muted small">{formatDate(c.issuedAt)}</span>
                      </button>
                    </td>
                    <td>
                      {c.title}
                      {(c.validFrom || c.validTo) && (
                        <div className="muted small">{c.validFrom ? formatDate(c.validFrom) : '…'} – {c.validTo ? formatDate(c.validTo) : '…'}</div>
                      )}
                    </td>
                    <td><PatientLink patientId={c.patientId}>{c.personName}</PatientLink></td>
                    <td>{c.doctorName}{c.specialty && <div className="muted small">{t(c.specialty)}</div>}</td>
                    <td><span className={`badge badge-${STATE_TONE[st]}`}>{STATE_LABEL[st]()}</span></td>
                  </tr>
                )
              })}
            </tbody>
          </table>
        </div>
      )}
      {data && <Pagination page={data.page} totalPages={data.totalPages} onChange={setPage} />}

      {open && (
        <Modal title={t("Ma'lumotnoma")} onClose={() => { setOpen(null); setRevoking(null) }} wide>
          <CertificateCard cert={open} showQr actions={revoking ? null : <>
            <button type="button" className="btn btn-primary btn-sm" onClick={() => download(open)}>{t("PDF yuklab olish")}</button>
            <a className="btn btn-ghost btn-sm" href={`/verify/${open.token}`} target="_blank" rel="noreferrer">{t("Tekshirish sahifasi")}</a>
            {!open.revoked && (
              <button type="button" className="btn btn-ghost btn-sm" onClick={() => setRevoking({ id: open.id, number: open.number, reason: '' })}>
                {t("Bekor qilish")}
              </button>
            )}
          </>} />
          {revoking && (
            <form className="stack cert-revoke-form" onSubmit={revoke}>
              <Field label={t("Bekor qilish sababi")} name="reason" value={revoking.reason} maxLength={200} required
                placeholder={t("Sabab, masalan: xato kiritilgan")} onChange={(e) => setRevoking({ ...revoking, reason: e.target.value })} />
              <p className="muted small">{t("Bekor qilingach, QR-kod orqali tekshirganda “bekor qilingan” deb chiqadi. Amal jurnalga yoziladi.")}</p>
              <div className="row-actions">
                <button type="submit" className="btn btn-danger btn-sm">{t("Bekor qilish")}</button>
                <button type="button" className="btn btn-ghost btn-sm" onClick={() => setRevoking(null)}>{t("Yopish")}</button>
              </div>
            </form>
          )}
        </Modal>
      )}
    </div>
  )
}
