import { useEffect, useState } from 'react'
import { queueApi } from '../api/endpoints.js'
import { useQueueStream } from '../hooks/useQueueStream.js'
import { formatLongDate } from '../utils/format.js'
import { t } from '../i18n/index.js'

/**
 * Kutish zalidagi televizor uchun ekran: /queue. Kirish talab qilinmaydi va bemor ismlari ko'rsatilmaydi,
 * faqat navbat raqami, shifokor va xona. Ma'lumot serverdan jonli oqim orqali keladi.
 */
export default function QueueBoardPage() {
  const [board, setBoard] = useState(null)
  const [now, setNow] = useState(new Date())
  const connected = useQueueStream(setBoard)

  // Oqim ulanmay qolsa ham ekran bo'sh turmasligi uchun
  useEffect(() => {
    queueApi.board().then((b) => setBoard((current) => current ?? b)).catch(() => {})
    const timer = setInterval(() => setNow(new Date()), 10_000)
    return () => clearInterval(timer)
  }, [])

  const serving = board?.nowServing ?? []
  const waiting = board?.waiting ?? []
  const clock = `${String(now.getHours()).padStart(2, '0')}:${String(now.getMinutes()).padStart(2, '0')}`

  return (
    <div className="board">
      <header className="board-head">
        <span className="board-brand">
          <span className="brand-mark" aria-hidden="true" />
          {t('BaxaMed klinikasi')}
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
                    <strong>{e.room ? t('{room}-xona', { room: e.room }) : e.specialty}</strong>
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
        <span className={`board-status${connected ? ' is-on' : ''}`}>{connected ? t('Jonli') : t('Ulanmoqda')}</span>
      </footer>
    </div>
  )
}
