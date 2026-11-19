import { t } from '../i18n/index.js'
import { STATUS } from '../utils/format.js'

export default function StatusBadge({ status }) {
  const s = STATUS[status] ?? { label: status, tone: 'muted' }
  return <span className={`badge badge-${s.tone}`}>{t(s.label)}</span>
}
