import { useEffect, useState } from 'react'
import { t } from '../i18n/index.js'

/** Backend shu versiyada bo'lishi kerak (klinika-backend: config/VersionController.VERSION). */
export const EXPECTED_VERSION = '16.12'
export const EXPECTED_SCHEMA = 27

/**
 * Backend ishlamasa yoki eski versiya ishlayotgan bo'lsa (yangi kod yuklangan, lekin Docker qayta yig'ilmagan),
 * sahifa tepasida tushunarli ogohlantirish chiqaradi. Aks holda hech narsa ko'rsatmaydi.
 */
export default function BackendStatus() {
  const [state, setState] = useState(null) // null | 'down' | 'old' | { schema }

  useEffect(() => {
    let live = true
    const check = async () => {
      try {
        const res = await fetch('/api/version')
        if (!live) return
        if (res.status === 404 || res.status === 401 || res.status === 403) return setState('old')
        if (!res.ok) return setState('down')
        const data = await res.json()
        if (data.version !== EXPECTED_VERSION) return setState('old')
        if (data.schema < EXPECTED_SCHEMA) return setState({ schema: data.schema })
        setState(null)
      } catch {
        if (live) setState('down')
      }
    }
    check()
    const timer = setInterval(check, 30000)
    return () => {
      live = false
      clearInterval(timer)
    }
  }, [])

  if (!state) return null
  // Lokal kompyuterda dasturchi uchun buyruqlar; internetdagi saytda mehmonlar oddiy xabarni ko'radi,
  // texnik qism esa yig'ilgan holda (administrator uchun) turadi.
  const local = ['localhost', '127.0.0.1'].includes(window.location.hostname)
  const prod = 'docker compose -f docker-compose.prod.yml --profile tunnel'
  return (
    <div className="backend-banner" role="alert">
      <div className="container">
        {!local ? (
          <>
            <strong>{state === 'down' ? t("Sayt vaqtincha ishlamayapti.") : t("Sayt yangilanmoqda.")}</strong>{' '}
            {t("Bir necha daqiqadan keyin sahifani yangilang.")}
            <details className="backend-tech">
              <summary>{t("Administrator uchun")}</summary>
              {state === 'down' ? t("Backend javob bermayapti. klinika-backend papkasida holat va xatoni ko'ring:")
                : typeof state === 'object' ? t("(migratsiya V{0}, kerak V{1}). Backend loglarida Flyway xatosini qidiring.", { 0: state.schema, 1: EXPECTED_SCHEMA })
                  : t("Backend eski versiyada. klinika-backend papkasida qayta yig'ing:")}
              <pre className="code-block">{state === 'old'
                ? `${prod} up -d --build`
                : `${prod} ps -a\n${prod} logs api --tail 60`}</pre>
            </details>
          </>
        ) : (
          <>
            {state === 'down' && (
              <>
                <strong>{t("Backend ishlamayapti.")}</strong>{' '}{t("klinika-backend papkasida")}{' '}<code>docker compose up --build</code>{' '}{t("ni ishga tushiring va terminalda xato yo'qligini tekshiring.")}
              </>
            )}
            {state === 'old' && (
              <>
                <strong>{t("Backend eski versiyada ishlayapti")}</strong>{t(", shuning uchun yangi bo'limlar ishlamaydi. klinika-backend papkasida:")}{' '}<code>docker compose down</code>{t(", keyin")}{' '}<code>docker compose up --build</code>.
              </>
            )}
            {typeof state === 'object' && (
              <>
                <strong>{t("Baza yangilanmagan")}</strong>{' '}{t("(migratsiya V{0}, kerak V{1}). Backend loglarida Flyway xatosini qidiring.", { 0: state.schema, 1: EXPECTED_SCHEMA })}
              </>
            )}
          </>
        )}
      </div>
    </div>
  )
}
