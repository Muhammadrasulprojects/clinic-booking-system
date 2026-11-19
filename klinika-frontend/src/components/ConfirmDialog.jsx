import { t } from '../i18n/index.js'
import { useState } from 'react'
import Modal from './Modal.jsx'
import Alert from './Alert.jsx'

/** Xavfli amaldan oldin so'raladigan oyna. onConfirm promise qaytarishi mumkin. */
export default function ConfirmDialog({ title, children, confirmText, danger, onConfirm, onClose }) {
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)

  const handle = async () => {
    setBusy(true)
    setError(null)
    try {
      await onConfirm()
      onClose()
    } catch (e) {
      setError(e.message)
      setBusy(false)
    }
  }

  return (
    <Modal
      title={title}
      onClose={onClose}
      footer={
        <>
          <button type="button" className="btn btn-ghost" onClick={onClose} disabled={busy}>
            {t('Ortga')}
          </button>
          <button type="button" className={`btn ${danger ? 'btn-danger' : 'btn-primary'}`} onClick={handle} disabled={busy}>
            {busy ? t('Bajarilmoqda') : confirmText}
          </button>
        </>
      }
    >
      <div className="stack">
        <div>{children}</div>
        <Alert>{error}</Alert>
      </div>
    </Modal>
  )
}
