import { Link, useParams } from 'react-router-dom'
import { verifyApi } from '../api/endpoints.js'
import { useLoad } from '../hooks/useLoad.js'
import Loading from '../components/Loading.jsx'
import CertificateCard from '../components/CertificateCard.jsx'
import { t } from '../i18n/index.js'

/**
 * Ommaviy sahifa: QR-kod yoki havola orqali ma'lumotnoma haqiqiyligini tekshirish (16.11: to'liq karta).
 * Maxfiylik uchun ism qisqartiriladi, tashxis va hujjat matni ko'rsatilmaydi.
 */
export default function VerifyPage() {
  const { token } = useParams()
  const { data, loading, error } = useLoad(() => verifyApi.check(token), [token])
  return (
    <div className="container page verify-page">
      <p className="verify-kicker">{t("Ma'lumotnomani tekshirish")}</p>
      {loading ? <Loading /> : error ? (
        <div className="cert-card is-error">
          <header className="cert-card-head">
            <span className="cert-seal" aria-hidden="true">?</span>
            <div className="cert-card-titles">
              <p className="cert-card-state">{t("Tekshirib bo'lmadi")}</p>
              <h1 className="h3">{error.message}</h1>
            </div>
          </header>
          <p className="cert-card-hint">{t("Internet aloqasini tekshirib, sahifani qayta oching.")}</p>
        </div>
      ) : !data?.found ? (
        <div className="cert-card is-missing">
          <header className="cert-card-head">
            <span className="cert-seal" aria-hidden="true">✗</span>
            <div className="cert-card-titles">
              <p className="cert-card-state">{t("✗ Bunday ma'lumotnoma topilmadi.")}</p>
              <h1 className="h3">{t("Hujjat soxta bo'lishi mumkin.")}</h1>
            </div>
          </header>
          <ul className="verify-tips">
            <li>{t("QR-kodni qayta skanerlang: havola to'liq ochilganiga ishonch hosil qiling.")}</li>
            <li>{t("Havolani qo'lda yozgan bo'lsangiz, harflarini tekshiring.")}</li>
            <li>{t("Shubha qolsa, klinikaga qo'ng'iroq qilib, ma'lumotnoma raqamini ayting.")}</li>
          </ul>
          <footer className="cert-card-foot"><span>BaxaMed</span><Link to="/">{t("Bosh sahifa")}</Link></footer>
        </div>
      ) : (
        <>
          <CertificateCard cert={data} isPublic />
          <p className="muted small verify-note">{t("Maxfiylik uchun to'liq ism va tashxis ko'rsatilmaydi.")}</p>
        </>
      )}
    </div>
  )
}
