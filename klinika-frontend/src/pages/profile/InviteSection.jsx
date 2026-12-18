import { useState } from 'react'
import { appointmentApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import { formatDate, formatSum } from '../../utils/format.js'
import { t } from '../../i18n/index.js'

/** Do'st taklif qilish kodi va bemorning kuponlari (profilda ko'rinadi). */
export default function InviteBlock() {
  const { data } = useLoad(() => appointmentApi.invite().catch(() => null), [])
  const [copied, setCopied] = useState(null)
  if (!data) return null
  // 16.9: havola ham: do'st uni ochsa, ro'yxatdan o'tish formasida kod o'zi yozilgan bo'ladi
  const link = `${window.location.origin}/register?ref=${encodeURIComponent(data.code)}`
  const copy = async (what, text) => {
    try {
      await navigator.clipboard.writeText(text)
      setCopied(what)
    } catch { /* clipboard bo'lmasa, kod ekranda turibdi */ }
  }
  const share = () => navigator.share?.({ title: t('BaxaMed klinikasi'), text: t("Shu havola orqali ro'yxatdan o'ting: birinchi qabulingizga chegirma"), url: link })
    .catch(() => {})
  return (
    <section className="panel" aria-labelledby="inv-title">
      <h2 id="inv-title" className="h3">{t("Do'stingizni taklif qiling")}</h2>
      <p className="muted">
        {t("Do'stingiz ro'yxatdan o'tayotganda shu kodni kiritsa va birinchi qabuli uchun to'lasa, ikkalangizga {p}% chegirma kuponi beriladi.", { p: data.percent })}
      </p>
      <p><span className="code-box">{data.code}</span>{' '}
        <button type="button" className="btn btn-ghost btn-sm" onClick={() => copy('code', data.code)}>
          {copied === 'code' ? t('Nusxalandi') : t('Nusxalash')}
        </button></p>
      <div className="row-actions">
        <button type="button" className="btn btn-ghost btn-sm" onClick={() => copy('link', link)}>
          {copied === 'link' ? t('Havola nusxalandi') : t('Taklif havolasini nusxalash')}
        </button>
        {typeof navigator.share === 'function' && (
          <button type="button" className="btn btn-ghost btn-sm" onClick={share}>{t('Ulashish')}</button>
        )}
      </div>
      <p className="muted small">{t('Taklif qilinganlar')}: {data.invited} · {t('Mukofot olingan')}: {data.rewarded}</p>
      {data.coupons?.length > 0 && (
        <>
          <h3 className="h4">{t('Kuponlarim')}</h3>
          <ul className="plain-list">
            {data.coupons.map((c) => (
              <li key={c.code} className="plain-row">
                <span className="code-box" style={{ fontSize: '1rem' }}>{c.code}</span>
                <span className="grow muted small">
                  {c.kind === 'PERCENT' ? `${Number(c.value)}%` : formatSum(c.value)}
                  {c.maxDiscount && ` (${t('eng ko\'pi')} ${formatSum(c.maxDiscount)})`} · {t('muddati')}: {formatDate(c.validTo)}
                </span>
              </li>
            ))}
          </ul>
          <p className="muted small">{t('Kuponni registratorga ayting: to\'lov paytida qo\'llaydi.')}</p>
        </>
      )}
    </section>
  )
}
