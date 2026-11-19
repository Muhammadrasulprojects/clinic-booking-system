import { useState } from 'react'
import Alert from './Alert.jsx'
import { formatDayMonth, formatSize } from '../utils/format.js'
import { t } from '../i18n/index.js'

/**
 * Tahlil natijalari ro'yxati. download(result) faylni yuklab oladi; onRemove berilsa va canRemove(result) true bo'lsa,
 * "O'chirish" tugmasi chiqadi (shifokor o'zi yuklagan fayl uchun).
 */
export default function LabResultList({ results, download, onRemove, canRemove, showPerson = false }) {
  const [busyId, setBusyId] = useState(null)
  const [error, setError] = useState(null)

  const run = async (id, action) => {
    setBusyId(id)
    setError(null)
    try {
      await action()
    } catch (err) {
      setError(err.message)
    } finally {
      setBusyId(null)
    }
  }

  return (
    <>
      <Alert onClose={() => setError(null)}>{error}</Alert>
      <ul className="lab-list">
        {results.map((r) => (
          <li key={r.id}>
            <span className={`file-kind file-kind-${r.contentType === 'application/pdf' ? 'pdf' : 'img'}`} aria-hidden="true">
              {r.contentType === 'application/pdf' ? 'PDF' : t('Rasm')}
            </span>
            <div className="lab-main">
              <strong>{r.title}</strong>
              <span className="muted small">
                {showPerson && `${r.patientName} · `}
                {formatDayMonth(r.createdAt)} · {formatSize(r.sizeBytes)} · {r.uploadedByName}
              </span>
            </div>
            <div className="lab-actions">
              <button type="button" className="btn btn-ghost btn-sm" disabled={busyId === r.id}
                onClick={() => run(r.id, () => download(r))}>
                {busyId === r.id ? t('Tayyorlanmoqda') : t('Yuklab olish')}
              </button>
              {onRemove && canRemove?.(r) && (
                <button type="button" className="btn btn-ghost btn-sm text-danger" disabled={busyId === r.id}
                  onClick={() => run(r.id, () => onRemove(r))}>
                  {t("O'chirish")}
                </button>
              )}
            </div>
          </li>
        ))}
      </ul>
    </>
  )
}
