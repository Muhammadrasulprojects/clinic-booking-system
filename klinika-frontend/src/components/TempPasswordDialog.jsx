import { useState } from 'react'
import Modal from './Modal.jsx'
import Alert from './Alert.jsx'
import { t } from '../i18n/index.js'

/** Vaqtinchalik parol: faqat shu oynada bir marta ko'rinadi (yopilgach qayta ko'rib bo'lmaydi). */
export default function TempPasswordDialog({ issued, onClose }) {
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
        <p className="muted small">{t("Kirish uchun: {0}", { 0: issued.email ?? issued.user.email })}</p>
        <Alert tone="info">{t("Parolni faqat o'sha odamga, shaxsan yoki telefonda ayting. Bu oyna yopilgach, parolni qayta ko'rib bo'lmaydi. Birinchi kirishda u o'z parolini qo'yadi.")}</Alert>
      </div>
    </Modal>
  )
}
