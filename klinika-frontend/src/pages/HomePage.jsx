import { t } from '../i18n/index.js'
import { Link } from 'react-router-dom'
import { specialtyApi } from '../api/endpoints.js'
import { useLoad } from '../hooks/useLoad.js'
import { useAuth } from '../auth/AuthContext.jsx'

const STEPS = [
  { title: t("Shifokorni tanlang"), text: t("Mutaxassislik bo'yicha saralang yoki ism bilan qidiring.") },
  { title: t("Bo'sh vaqtni belgilang"), text: t("Kalendarda faqat haqiqatan bo'sh vaqtlar ko'rinadi.") },
  { title: t("Klinikaga keling"), text: t("Qabul \"Mening qabullarim\" bo'limida saqlanadi. Rejangiz o'zgarsa, 2 soat oldin bekor qila olasiz.") },
]

export default function HomePage() {
  const { user } = useAuth()
  const { data: specialties } = useLoad(() => specialtyApi.list(), [], 'specialties')

  return (
    <>
      <section className="hero">
        <div className="container hero-grid">
          <div className="hero-copy">
            <p className="eyebrow">{t("Toshkent · 2014-yildan beri")}</p>
            <h1>{t('Shifokor qabuliga navbatsiz yoziling')}</h1>
            <svg className="pulse-line" viewBox="0 0 320 40" aria-hidden="true" focusable="false">
              <path d="M0 22h96l10-14 14 28 12-34 12 32 8-12h168" />
            </svg>
            <p className="lead">
              {t("BaxaMed klinikasida shifokorni tanlang, uning bo'sh vaqtlarini ko'ring va qabulni bir daqiqada band qiling. Qo'ng'iroq qilish va kutish shart emas.")}
            </p>
            <div className="actions">
              <Link to="/doctors" className="btn btn-primary btn-lg">
                {t('Shifokorni tanlash')}
              </Link>
              {!user && (
                <Link to="/register" className="btn btn-ghost btn-lg">
                  {t("Ro'yxatdan o'tish")}
                </Link>
              )}
            </div>
          </div>

          <nav className="specialty-index" aria-label={t('Mutaxassisliklar')}>
            <p className="specialty-index-title">{t('Qaysi shifokor kerak?')}</p>
            <ul>
              {(specialties ?? []).map((s) => (
                <li key={s.id}>
                  <Link to={`/doctors?specialtyId=${s.id}`}>
                    <span>{t(s.name)}</span>
                    <span className="specialty-arrow" aria-hidden="true">→</span>
                  </Link>
                </li>
              ))}
            </ul>
          </nav>
        </div>
      </section>

      <section className="section">
        <div className="container">
          <h2>{t('Qanday ishlaydi')}</h2>
          <ol className="steps">
            {STEPS.map((s) => (
              <li key={s.title}>
                <h3>{t(s.title)}</h3>
                <p>{t(s.text)}</p>
              </li>
            ))}
          </ol>
        </div>
      </section>

      <section className="section section-tint">
        <div className="container contact-grid">
          <div>
            <h2>{t('Klinika haqida')}</h2>
            <p className="measure">
              {t("BaxaMed klinikasi 2014-yildan beri kattalar va bolalarni qabul qiladi. Bir binoda terapevt, kardiolog, stomatolog va boshqa mutaxassislar ishlaydi, tahlillar shu yerning o'zida topshiriladi.")}
            </p>
          </div>
          <dl className="contact-list">
            <div>
              <dt>{t('Manzil')}</dt>
              <dd>{t("Toshkent, Chilonzor tumani, Bunyodkor shoh ko'chasi, 12")}</dd>
            </div>
            <div>
              <dt>{t('Telefon')}</dt>
              <dd>
                <a href="tel:+998712000000">+998 71 200 00 00</a>
              </dd>
            </div>
            <div>
              <dt>{t('Ish vaqti')}</dt>
              <dd>{t('Dushanbadan shanbagacha, 08:00 dan 20:00 gacha')}</dd>
            </div>
          </dl>
        </div>
      </section>
    </>
  )
}
