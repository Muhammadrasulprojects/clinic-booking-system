import { useCallback, useEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { doctorApi, specialtyApi } from '../api/endpoints.js'
import { useLoad } from '../hooks/useLoad.js'
import { useAuth } from '../auth/AuthContext.jsx'
import { useReveal } from '../hooks/useReveal.js'
import HeroScene from './home/HeroScene.jsx'
import { t } from '../i18n/index.js'

const STEPS = [
  { title: t("Shifokorni tanlang"), text: t("Mutaxassislik bo'yicha saralang yoki ism bilan qidiring.") },
  { title: t("Bo'sh vaqtni belgilang"), text: t("Kalendarda faqat haqiqatan bo'sh vaqtlar ko'rinadi.") },
  { title: t("Klinikaga keling"), text: t("Qabul \"Mening qabullarim\" bo'limida saqlanadi. Rejangiz o'zgarsa, 2 soat oldin bekor qila olasiz.") },
]

// 3D sahnadagi shakllar va ular haqida qisqa, haqiqiy faktlar (particleScene.js dagi tartibda)
const SHAPES = [
  { name: t("Klinika belgisi"), fact: t("Bir binoda: qabul, tahlil va davolash") },
  { name: t("Yurak"), fact: t("Yurak bir kunda taxminan 100 000 marta uradi") },
  { name: t("DNK"), fact: t("Bitta hujayradagi DNK yoyilsa, taxminan 2 metr chiqadi") },
  { name: "BaxaMed", fact: t("2014-yildan beri kattalar va bolalarni qabul qilamiz") },
  { name: t("Hujayra"), fact: t("Inson tanasida taxminan 37 trillion hujayra bor") },
]

const FOUNDED = 2014

export default function HomePage() {
  const { user } = useAuth()
  const { data: specialties } = useLoad(() => specialtyApi.list(), [], 'specialties')
  const { data: doctors } = useLoad(() => doctorApi.list({ size: 1 }), [], 'home:doctors')
  const scene = useRef(null)
  const [shape, setShape] = useState(0)
  useReveal([specialties])

  // Bo'sh joy bosilsa (tugma yoki havola emas) — zarb to'lqini va keyingi shakl
  const onHeroClick = useCallback((e) => {
    if (e.target.closest('a, button')) return
    scene.current?.next()
  }, [])

  const words = t('Shifokor qabuliga navbatsiz yoziling').split(' ')
  const years = new Date().getFullYear() - FOUNDED

  return (
    <>
      <section className="hero3d" onClick={onHeroClick}>
        <HeroScene controlRef={scene} onShape={setShape} />
        <div className="hero3d-glow" aria-hidden="true" />
        <div className="container hero3d-inner">
          <div className="hero3d-copy">
            <p className="eyebrow hero3d-eyebrow">{t("Toshkent · 2014-yildan beri")}</p>
            <h1 className="kinetic">
              {words.map((w, i) => (
                <span key={i}>
                  <span className="kinetic-word" style={{ '--i': i }}><span>{w}</span></span>{' '}
                </span>
              ))}
            </h1>
            <p className="lead hero3d-lead">
              {t("BaxaMed klinikasida shifokorni tanlang, uning bo'sh vaqtlarini ko'ring va qabulni bir daqiqada band qiling. Qo'ng'iroq qilish va kutish shart emas.")}
            </p>
            <div className="actions hero3d-actions">
              <Link to="/doctors" className="btn btn-primary btn-lg btn-glow">
                {t('Shifokorni tanlash')}
              </Link>
              {!user && (
                <Link to="/register" className="btn btn-lg btn-ghost-light">
                  {t("Ro'yxatdan o'tish")}
                </Link>
              )}
            </div>
          </div>
        </div>

        <div className="hero3d-caption" aria-live="polite">
          <div className="hero3d-dots" aria-hidden="true">
            {SHAPES.map((s, i) => <span key={s.name} className={i === shape ? 'is-on' : ''} />)}
          </div>
          <p key={shape} className="hero3d-fact">
            <strong>{SHAPES[shape].name}</strong> · {SHAPES[shape].fact}
          </p>
          <button type="button" className="hero3d-next" onClick={() => scene.current?.next()}>
            {t("Keyingi shakl")} →
          </button>
        </div>
        <div className="hero3d-scroll" aria-hidden="true"><span /></div>
      </section>

      <section className="stats-band" aria-label={t("Klinika raqamlarda")}>
        <div className="container">
          <div className="home-stats">
            <Stat value={years} suffix="+" label={t("yil tajriba")} />
            <Stat value={specialties?.length} label={t("yo'nalish")} />
            <Stat value={doctors?.totalElements} label={t("shifokor")} />
            <Stat value={6} label={t("kun haftasiga, 08:00–20:00")} />
          </div>
        </div>
      </section>

      <section className="section">
        <div className="container">
          <div className="section-intro" data-reveal>
            <p className="eyebrow">{t('Mutaxassisliklar')}</p>
            <h2>{t('Qaysi shifokor kerak?')}</h2>
          </div>
          <ul className="spec-grid">
            {(specialties ?? []).map((s, i) => (
              <li key={s.id} data-reveal style={{ '--d': `${(i % 6) * 60}ms` }}>
                <TiltCard to={`/doctors?specialtyId=${s.id}`}>
                  <span className="spec-index">{String(i + 1).padStart(2, '0')}</span>
                  <span className="spec-name">{t(s.name)}</span>
                  <span className="spec-go" aria-hidden="true">→</span>
                </TiltCard>
              </li>
            ))}
          </ul>
        </div>
      </section>

      <section className="section">
        <div className="container">
          <h2 data-reveal>{t('Qanday ishlaydi')}</h2>
          <ol className="steps">
            {STEPS.map((s, i) => (
              <li key={s.title} data-reveal style={{ '--d': `${i * 120}ms` }}>
                <h3>{t(s.title)}</h3>
                <p>{t(s.text)}</p>
              </li>
            ))}
          </ol>
        </div>
      </section>

      <section className="section section-tint">
        <div className="container contact-grid" data-reveal>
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

/** Ko'rinishga kirganda 0 dan sanab chiqadigan raqam. */
function Stat({ value, suffix = '', label }) {
  const ref = useRef(null)
  const [shown, setShown] = useState(0)
  useEffect(() => {
    if (value == null) return undefined
    const el = ref.current
    const calm = window.matchMedia?.('(prefers-reduced-motion: reduce)').matches
    if (calm || !('IntersectionObserver' in window)) {
      setShown(value)
      return undefined
    }
    let raf = 0
    const io = new IntersectionObserver(([e]) => {
      if (!e.isIntersecting) return
      io.disconnect()
      const start = performance.now()
      const tick = (now) => {
        const k = Math.min(1, (now - start) / 1200)
        setShown(Math.round(value * (1 - (1 - k) ** 3)))
        if (k < 1) raf = requestAnimationFrame(tick)
      }
      raf = requestAnimationFrame(tick)
    }, { threshold: 0.4 })
    io.observe(el)
    return () => {
      io.disconnect()
      cancelAnimationFrame(raf)
    }
  }, [value])
  return (
    <div className="home-stat" ref={ref}>
      <strong>{value == null ? '—' : `${shown}${suffix}`}</strong>
      <span>{label}</span>
    </div>
  )
}

/** Sichqoncha ortidan 3D og'adigan va nur ergashadigan karta. */
function TiltCard({ to, children }) {
  const ref = useRef(null)
  const onMove = (e) => {
    const el = ref.current
    if (!el || e.pointerType === 'touch') return
    const r = el.getBoundingClientRect()
    const x = (e.clientX - r.left) / r.width
    const y = (e.clientY - r.top) / r.height
    el.style.setProperty('--rx', `${(0.5 - y) * 10}deg`)
    el.style.setProperty('--ry', `${(x - 0.5) * 12}deg`)
    el.style.setProperty('--mx', `${x * 100}%`)
    el.style.setProperty('--my', `${y * 100}%`)
  }
  const onLeave = () => {
    const el = ref.current
    if (!el) return
    el.style.setProperty('--rx', '0deg')
    el.style.setProperty('--ry', '0deg')
  }
  return (
    <Link ref={ref} to={to} className="tilt-card" onPointerMove={onMove} onPointerLeave={onLeave}>
      {children}
    </Link>
  )
}
