import { useState } from 'react'
import { useAuth } from '../../auth/AuthContext.jsx'
import { securityApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Alert from '../../components/Alert.jsx'
import { t } from '../../i18n/index.js'
import { PasswordDialog, EnableTwoFactorDialog, DisableTwoFactorDialog, RecoveryCodesDialog } from './SecurityDialogs.jsx'
import { SessionsList } from './SessionsList.jsx'

/** Profil: parol, ikki bosqichli kirish (2FA) va faol seanslar. */
export default function SecuritySection() {
  const { user } = useAuth()
  const [notice, setNotice] = useState(null)
  const [dialog, setDialog] = useState(null) // 'password' | 'enable2fa' | 'disable2fa' | 'codes'

  return (
    <section className="panel stack profile-section" id="security" aria-labelledby="security-title">
      <div>
        <h2 id="security-title" className="h3">{t('Xavfsizlik')}</h2>
        <p className="muted small">{t("Parol, ikki bosqichli kirish va hisobingizga kirilgan qurilmalar.")}</p>
      </div>
      <Alert tone="success" onClose={() => setNotice(null)}>{notice}</Alert>
      {user.role === 'ADMIN' && !user.twoFactorEnabled && (
        <Alert tone="info">
          {t("Administrator akkaunti hamma ma'lumotga kira oladi. Ikki bosqichli kirishni yoqing: parol o'g'irlansa ham hisobingizga kirib bo'lmaydi.")}
        </Alert>
      )}

      <div className="security-row">
        <div>
          <strong>{t('Parol')}</strong>
          <p className="muted small">{t("Almashtirilganda boshqa qurilmalardan chiqiladi.")}</p>
        </div>
        <button type="button" className="btn btn-ghost btn-sm" onClick={() => setDialog('password')}>
          {t("Parolni o'zgartirish")}
        </button>
      </div>

      <TwoFactorRow onAction={setDialog} />

      <SessionsList onNotice={setNotice} />

      {dialog === 'password' && (
        <PasswordDialog onClose={() => setDialog(null)} onDone={() => {
          setDialog(null)
          setNotice(t("Parol o'zgartirildi. Boshqa qurilmalardan chiqildi."))
        }} />
      )}
      {dialog === 'enable2fa' && <EnableTwoFactorDialog onClose={() => setDialog(null)} />}
      {dialog === 'disable2fa' && (
        <DisableTwoFactorDialog onClose={() => setDialog(null)} onDone={() => {
          setDialog(null)
          setNotice(t("Ikki bosqichli kirish o'chirildi."))
        }} />
      )}
      {dialog === 'codes' && <RecoveryCodesDialog onClose={() => setDialog(null)} />}
    </section>
  )
}

function TwoFactorRow({ onAction }) {
  const { user } = useAuth()
  const { data: status } = useLoad(() => securityApi.twoFactor(), [user.twoFactorEnabled])
  const enabled = status?.enabled ?? user.twoFactorEnabled

  return (
    <div className="security-row">
      <div>
        <strong>{t('Ikki bosqichli kirish')}</strong>{' '}
        <span className={`badge badge-${enabled ? 'confirmed' : 'muted'}`}>{enabled ? t('Yoqilgan') : t("O'chirilgan")}</span>
        <p className="muted small">
          {enabled
            ? t("Kirishda paroldan keyin telefon ilovasidagi kod so'raladi. Zaxira kodlar: {0} ta qoldi.", { 0: status?.recoveryCodesLeft ?? '…' })
            : t("Paroldan tashqari telefon ilovasidagi (Google Authenticator, Microsoft Authenticator) 6 xonali kod so'raladi.")}
        </p>
      </div>
      <div className="row-actions">
        {enabled ? (
          <>
            <button type="button" className="btn btn-ghost btn-sm" onClick={() => onAction('codes')}>{t('Yangi zaxira kodlar')}</button>
            <button type="button" className="btn btn-ghost btn-sm" onClick={() => onAction('disable2fa')}>{t("O'chirish")}</button>
          </>
        ) : (
          <button type="button" className="btn btn-primary btn-sm" onClick={() => onAction('enable2fa')}>{t('Yoqish')}</button>
        )}
      </div>
    </div>
  )
}
