import { Link } from 'react-router-dom'
import { specialtyApi } from '../api/endpoints.js'
import { useLoad } from '../hooks/useLoad.js'
import { useAuth } from '../auth/AuthContext.jsx'

const STEPS = [
  { title: 'Shifokorni tanlang', text: "Mutaxassislik bo'yicha saralang yoki ism bilan qidiring." },
  { title: "Bo'sh vaqtni belgilang", text: "Kalendarda faqat haqiqatan bo'sh vaqtlar ko'rinadi." },
  { title: 'Klinikaga keling', text: "Qabul \"Mening qabullarim\" bo'limida saqlanadi. Rejangiz o'zgarsa, 2 soat oldin bekor qila olasiz." },
]

export default function HomePage() {
  const { user } = useAuth()
  const { data: specialties } = useLoad(() => specialtyApi.list(), [])

  return (
    <>
      <section className="hero">
        <div className="container hero-grid">
          <div className="hero-copy">
            <h1>Shifokor qabuliga navbatsiz yoziling</h1>
            <p className="lead">
              BaxaMed klinikasida shifokorni tanlang, uning bo'sh vaqtlarini ko'ring va qabulni bir daqiqada band qiling.
              Qo'ng'iroq qilish va kutish shart emas.
            </p>
            <div className="actions">
              <Link to="/doctors" className="btn btn-primary btn-lg">
                Shifokorni tanlash
              </Link>
              {!user && (
                <Link to="/register" className="btn btn-ghost btn-lg">
                  Ro'yxatdan o'tish
                </Link>
              )}
            </div>
          </div>

          <nav className="specialty-index" aria-label="Mutaxassisliklar">
            <p className="specialty-index-title">Qaysi shifokor kerak?</p>
            <ul>
              {(specialties ?? []).map((s) => (
                <li key={s.id}>
                  <Link to={`/doctors?specialtyId=${s.id}`}>{s.name}</Link>
                </li>
              ))}
            </ul>
          </nav>
        </div>
      </section>

      <section className="section">
        <div className="container">
          <h2>Qanday ishlaydi</h2>
          <ol className="steps">
            {STEPS.map((s) => (
              <li key={s.title}>
                <h3>{s.title}</h3>
                <p>{s.text}</p>
              </li>
            ))}
          </ol>
        </div>
      </section>

      <section className="section section-tint">
        <div className="container contact-grid">
          <div>
            <h2>Klinika haqida</h2>
            <p className="measure">
              BaxaMed klinikasi 2014-yildan beri kattalar va bolalarni qabul qiladi. Bir binoda terapevt, kardiolog,
              stomatolog va boshqa mutaxassislar ishlaydi, tahlillar shu yerning o'zida topshiriladi.
            </p>
          </div>
          <dl className="contact-list">
            <div>
              <dt>Manzil</dt>
              <dd>Toshkent, Chilonzor tumani, Bunyodkor shoh ko'chasi, 12</dd>
            </div>
            <div>
              <dt>Telefon</dt>
              <dd>
                <a href="tel:+998712000000">+998 71 200 00 00</a>
              </dd>
            </div>
            <div>
              <dt>Ish vaqti</dt>
              <dd>Dushanbadan shanbagacha, 08:00 dan 20:00 gacha</dd>
            </div>
          </dl>
        </div>
      </section>
    </>
  )
}
