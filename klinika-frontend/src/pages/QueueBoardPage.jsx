import { useEffect, useRef, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { queueApi } from '../api/endpoints.js'
import { useQueueStream } from '../hooks/useQueueStream.js'
import { useAuth } from '../auth/AuthContext.jsx'
import { formatLongDate } from '../utils/format.js'
import { getLang, t } from '../i18n/index.js'

const SPEECH_LANG = { uz: 'uz-UZ', ru: 'ru-RU', en: 'en-US' }

/** Qisqa ikki tonli "ding-dong": chaqiriq ovozidan oldin e'tiborni tortadi. */
function chime() {
  const Ctx = window.AudioContext || window.webkitAudioContext
  if (!Ctx) return
  const ctx = new Ctx()
  ;[880, 660].forEach((freq, i) => {
    const osc = ctx.createOscillator()
    const gain = ctx.createGain()
    osc.frequency.value = freq
    osc.connect(gain)
    gain.connect(ctx.destination)
    const start = ctx.currentTime + i * 0.35
    gain.gain.setValueAtTime(0.0001, start)
    gain.gain.exponentialRampToValueAtTime(0.3, start + 0.02)
    gain.gain.exponentialRampToValueAtTime(0.0001, start + 0.6)
    osc.start(start)
    osc.stop(start + 0.65)
  })
  setTimeout(() => ctx.close(), 1500)
}

/** "A-12 raqamli bemor, 204-xonaga kiring" — ekran tilida (o'zbek ovozi bo'lmasa, brauzer o'zi tanlaydi). */
function announce(entry) {
  if (!('speechSynthesis' in window)) return
  const lang = getLang()
  const ticket = entry.ticket.replace('-', ' ')
  const text = entry.room
    ? t('{0} raqamli bemor, {1}-xonaga kiring', { 0: ticket, 1: entry.room })
    : t('{0} raqamli bemor, {1} xonasiga kiring', { 0: ticket, 1: t(entry.specialty) })
  const say = () => {
    const u = new SpeechSynthesisUtterance(text)
    u.lang = SPEECH_LANG[lang] ?? 'uz-UZ'
    u.rate = 0.9
    window.speechSynthesis.speak(u)
  }
  setTimeout(say, 900)
  setTimeout(say, 5500) // eshitmay qolganlar uchun ikkinchi marta
}

/**
 * Kutish zalidagi televizor uchun ekran: /queue. Kirish talab qilinmaydi va bemor ismlari ko'rsatilmaydi,
 * faqat navbat raqami, shifokor va xona. Ma'lumot serverdan jonli oqim orqali keladi.
 *
 * Bir nechta qavat bo'lsa, har bir televizorga o'z xonalari: /queue?rooms=201,202,203
 * Yangi bemor chaqirilganda ovozli e'lon qilinadi (brauzer qoidasiga ko'ra avval bir marta "Ovozni yoqish" bosiladi).
 */
export default function QueueBoardPage() {
  const [params] = useSearchParams()
  const rooms = (params.get('rooms') ?? '').split(',').map((r) => r.trim()).filter(Boolean)
  const [board, setBoard] = useState(null)
  const [now, setNow] = useState(new Date())
  const [sound, setSound] = useState(false)
  const announced = useRef(null)
  const soundRef = useRef(sound)
  soundRef.current = sound

  const { user } = useAuth()
  const connected = useQueueStream((next, { initial }) => {
    setBoard(next)
    const latest = next?.nowServing?.find((e) => !rooms.length || rooms.includes(e.room))
    const key = latest ? `${latest.ticket}|${latest.calledAt}` : null
    // Ulangan zahoti kelgan holat e'lon qilinmaydi: faqat yangi chaqiriq
    if (!initial && key && key !== announced.current && soundRef.current) {
      chime()
      announce(latest)
    }
    announced.current = key ?? announced.current
  }, { demo: Boolean(user?.demo) })

  // Oqim ulanmay qolsa ham ekran bo'sh turmasligi uchun
  useEffect(() => {
    queueApi.board().then((b) => setBoard((current) => current ?? b)).catch(() => {})
    const timer = setInterval(() => setNow(new Date()), 10_000)
    return () => clearInterval(timer)
  }, [])

  // Televizor uxlab qolmasin (brauzer qo'llasa)
  useEffect(() => {
    let lock = null
    const request = () => navigator.wakeLock?.request('screen').then((l) => { lock = l }).catch(() => {})
    request()
    const onVisible = () => document.visibilityState === 'visible' && request()
    document.addEventListener('visibilitychange', onVisible)
    return () => {
      document.removeEventListener('visibilitychange', onVisible)
      lock?.release().catch(() => {})
    }
  }, [])

  const enableSound = () => {
    setSound(true)
    chime() // foydalanuvchi bosgan paytda ovoz "ochiladi"
    document.documentElement.requestFullscreen?.().catch(() => {})
  }

  const inRooms = (e) => !rooms.length || rooms.includes(e.room)
  const serving = (board?.nowServing ?? []).filter(inRooms)
  const waiting = (board?.waiting ?? []).filter(inRooms)
  const clock = `${String(now.getHours()).padStart(2, '0')}:${String(now.getMinutes()).padStart(2, '0')}`

  return (
    <div className="board">
      <header className="board-head">
        <span className="board-brand">
          <span className="brand-mark" aria-hidden="true" />
          {t('BaxaMed klinikasi')}
          {rooms.length > 0 && <span className="board-rooms">{t('Xonalar: {0}', { 0: rooms.join(', ') })}</span>}
        </span>
        <span className="board-clock">
          <span className="board-date">{formatLongDate(now)}</span>
          {clock}
        </span>
      </header>

      <main className="board-main">
        <section className="board-serving" aria-live="polite">
          <h1>{t('Hozir qabulda')}</h1>
          {serving.length === 0 ? (
            <p className="board-empty">{t("Chaqirilgan bemorlar yo'q")}</p>
          ) : (
            <ul>
              {serving.map((e, i) => (
                // key ichida calledAt: qayta chaqirilganda animatsiya yana ishlaydi
                <li key={`${e.ticket}-${e.calledAt}`} className={i === 0 ? 'is-latest' : ''}>
                  <span className="board-ticket">{e.ticket}</span>
                  <span className="board-where">
                    <strong>{e.room ? t('{room}-xona', { room: e.room }) : t(e.specialty)}</strong>
                    <span>{e.doctorName}</span>
                  </span>
                </li>
              ))}
            </ul>
          )}
        </section>

        <section className="board-waiting">
          <h2>{t('Navbatda')}: {waiting.length}</h2>
          {waiting.length === 0 ? (
            <p className="board-empty">{t("Kutayotganlar yo'q")}</p>
          ) : (
            <ul>
              {waiting.map((e) => (
                <li key={e.ticket}>
                  <span className="board-ticket">{e.ticket}</span>
                  <span className="board-doctor">{e.doctorName}</span>
                  {e.waitMinutes != null && <span className="board-wait">≈ {e.waitMinutes} {t('daqiqa')}</span>}
                </li>
              ))}
            </ul>
          )}
        </section>
      </main>

      <footer className="board-foot">
        <span>{t("Raqamingiz chiqqanda ko'rsatilgan xonaga kiring")}</span>
        <span className="board-foot-right">
          {!sound && (
            <button type="button" className="board-sound" onClick={enableSound}>
              {t('Ovozni yoqish')}
            </button>
          )}
          <span className={`board-status${connected ? ' is-on' : ''}`}>{connected ? t('Jonli') : t('Ulanmoqda')}</span>
        </span>
      </footer>
    </div>
  )
}
