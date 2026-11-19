import { t } from '../i18n/index.js'
export default function Loading({ text }) {
  return (
    <div className="loading" role="status">
      <span className="loading-dot" aria-hidden="true" />
      {text ?? t('Yuklanmoqda')}
    </div>
  )
}
