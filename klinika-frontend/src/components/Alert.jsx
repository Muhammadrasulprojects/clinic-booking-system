import { t } from '../i18n/index.js'
/** tone: "error" | "success" | "info" */
export default function Alert({ tone = 'error', children, onClose }) {
  if (!children) return null
  return (
    <div className={`alert alert-${tone}`} role={tone === 'error' ? 'alert' : 'status'}>
      <span>{children}</span>
      {onClose && (
        <button type="button" className="alert-close" onClick={onClose} aria-label={t('Yopish')}>
          ×
        </button>
      )}
    </div>
  )
}
