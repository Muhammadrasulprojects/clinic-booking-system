import { t } from '../i18n/index.js'
import { Link } from 'react-router-dom'

export default function NotFoundPage() {
  return (
    <div className="container page narrow">
      <h1>{t('Sahifa topilmadi')}</h1>
      <p className="muted">{t("Manzil noto'g'ri yozilgan yoki sahifa olib tashlangan.")}</p>
      <Link to="/" className="btn btn-primary">
        {t('Bosh sahifaga qaytish')}
      </Link>
    </div>
  )
}
