import { useParams } from 'react-router-dom'
import { verifyApi } from '../api/endpoints.js'
import { useLoad } from '../hooks/useLoad.js'
import Loading from '../components/Loading.jsx'
import { formatDate, formatDateTime } from '../utils/format.js'
import { t } from '../i18n/index.js'

/** Ommaviy sahifa: QR-kod orqali ma'lumotnoma haqiqiyligini tekshirish. */
export default function VerifyPage() {
  const { token } = useParams()
  const { data, loading, error } = useLoad(() => verifyApi.check(token), [token])
  return (
    <div className="container page">
      <div className="panel verify-card">
        <h1>{t("Ma'lumotnomani tekshirish")}</h1>
        {loading ? <Loading /> : error ? <p className="verify-bad">{t("Tekshirib bo'lmadi: {0}", { 0: error.message })}</p> : !data?.found ? (
          <p className="verify-bad"><strong>{t("✗ Bunday ma'lumotnoma topilmadi.")}</strong><br />{t("Hujjat soxta bo'lishi mumkin.")}</p>
        ) : (
          <>
            <p className={data.valid ? 'verify-ok' : 'verify-bad'}>
              <strong>{data.valid ? t("✓ Ma'lumotnoma haqiqiy") : t("✗ Ma'lumotnoma bekor qilingan")}</strong>
            </p>
            <dl className="dl-grid" style={{ textAlign: 'left' }}>
              <dt>{t("Raqami")}</dt><dd>{data.number}</dd>
              <dt>{t("Turi")}</dt><dd>{data.title}</dd>
              <dt>{t("Kimga")}</dt><dd>{data.personMasked}</dd>
              <dt>{t("Shifokor")}</dt><dd>{data.doctorName}</dd>
              <dt>{t("Berilgan")}</dt><dd>{formatDateTime(data.issuedAt)}</dd>
              {data.validFrom && <><dt>{t("Muddati")}</dt><dd>{formatDate(data.validFrom)} – {formatDate(data.validTo)}</dd></>}
            </dl>
            <p className="muted small">{t("Maxfiylik uchun to'liq ism va tashxis ko'rsatilmaydi.")}</p>
          </>
        )}
      </div>
    </div>
  )
}
