import { useState } from 'react'
import { appointmentApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import { formatDate, formatSum } from '../../utils/format.js'
import { t } from '../../i18n/index.js'

/** Do'st taklif qilish kodi va bemorning kuponlari (profilda ko'rinadi). */
export default function InviteBlock() {
  const { data } = useLoad(() => appointmentApi.invite().catch(() => null), [])
  const [copied, setCopied] = useState(false)
  if (!data) return null
  const copy = async () => {
    try {
      await navigator.clipboard.writeText(data.code)
      setCopied(true)
    } catch { /* clipboard bo'lmasa, kod ekranda turibdi */ }
  }
  return (
    <section className="panel" aria-labelledby="inv-title">
      <h2 id="inv-title" className="h3">{t("Do'stingizni taklif qiling")}</h2>
      <p className="muted">
        {t("Do'stingiz ro'yxatdan o'tayotganda shu kodni kiritsa va birinchi qabuli uchun to'lasa, ikkalangizga {p}% chegirma kuponi beriladi.", { p: data.percent })}
      </p>
      <p><span className="code-box">{data.code}</span>{' '}
        <button type="button" className="btn btn-ghost btn-sm" onClick={copy}>{copied ? t('Nusxalandi') : t('Nusxalash')}</button></p>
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
