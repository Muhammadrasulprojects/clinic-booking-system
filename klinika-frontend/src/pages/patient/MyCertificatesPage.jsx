import { useState } from 'react'
import { Link } from 'react-router-dom'
import { appointmentApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Loading from '../../components/Loading.jsx'
import Alert from '../../components/Alert.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import RecordsTabs from '../../components/RecordsTabs.jsx'
import Modal from '../../components/Modal.jsx'
import Qr from '../../components/Qr.jsx'
import CertificateCard, { certState, verifyUrl } from '../../components/CertificateCard.jsx'
import { formatDate } from '../../utils/format.js'
import { t } from '../../i18n/index.js'

/**
 * Bemorning ma'lumotnomalari (16.10): shifokor bergan har bir hujjat, uning QR-kodi (telefon kamerasi bilan
 * skanerlansa, tekshiruv sahifasi ochiladi), PDF yuklab olish va tekshiruv havolasi.
 */
export default function MyCertificatesPage() {
  const { data, error, loading } = useLoad(() => appointmentApi.certificates(), [], 'my:certificates')
  const [actionError, setActionError] = useState(null)
  const [open, setOpen] = useState(null)

  const download = async (c) => {
    setActionError(null)
    try {
      await appointmentApi.certificatePdf(c)
    } catch (err) {
      setActionError(err.message)
    }
  }

  return (
    <div className="container page narrow">
      <RecordsTabs />
      <div className="page-head"><h1>{t("Ma'lumotnomalar")}</h1></div>
      <p className="muted measure">
        {t("Shifokor bergan ma'lumotnomalar. Har birida QR-kod bor: uni ish joyi yoki o'qish joyida telefon kamerasi bilan skanerlab, hujjat haqiqiyligini tekshirishadi.")}
      </p>
      <Alert>{error?.message}</Alert>
      <Alert onClose={() => setActionError(null)}>{actionError}</Alert>
      {loading && !data ? <Loading /> : data?.length === 0 ? (
        <EmptyState title={t("Ma'lumotnomalar yo'q")}>{t("Shifokor qabulda ma'lumotnoma bersa, u shu yerda paydo bo'ladi.")}</EmptyState>
      ) : data && (
        <ul className="cert-list">
          {data.map((c) => <Certificate key={c.id} cert={c} onDownload={download} onOpen={setOpen} />)}
        </ul>
      )}
      {open && (
        <Modal title={t("Ma'lumotnoma")} onClose={() => setOpen(null)} wide>
          <CertificateCard cert={open} showQr actions={<>
            <button type="button" className="btn btn-primary btn-sm" onClick={() => download(open)}>{t('PDF yuklab olish')}</button>
            <Link className="btn btn-ghost btn-sm" to={`/verify/${open.token}`}>{t('Tekshirish sahifasi')}</Link>
          </>} />
        </Modal>
      )}
    </div>
  )
}

function Certificate({ cert, onDownload, onOpen }) {
  const state = certState(cert)
  return (
    <li className={`cert${cert.revoked ? ' is-revoked' : ''}`}>
      <div className="cert-text">
        <button type="button" className="cert-open" onClick={() => onOpen(cert)}>
          <strong><span className={`cert-dot is-${state.toLowerCase()}`} aria-hidden="true" />{cert.title}</strong>
          <span className="muted small">№ {cert.number} · {formatDate(cert.issuedAt)} · {cert.doctorName}</span>
          <span className="small">{cert.personName}</span>
          {(cert.validFrom || cert.validTo) && (
            <span className="small">{t('Muddati')}: {cert.validFrom ? formatDate(cert.validFrom) : '…'} – {cert.validTo ? formatDate(cert.validTo) : '…'}</span>
          )}
        </button>
        {cert.revoked && <span className="badge badge-danger">{t('Bekor qilingan')}</span>}
        <div className="row-actions">
          <button type="button" className="btn btn-primary btn-sm" onClick={() => onOpen(cert)}>{t('Batafsil')}</button>
          <button type="button" className="btn btn-ghost btn-sm" onClick={() => onDownload(cert)}>{t('PDF yuklab olish')}</button>
        </div>
      </div>
      <Qr value={verifyUrl(cert.token)} label={t("{0} ma'lumotnomasining QR-kodi", { 0: cert.number })} />
    </li>
  )
}
