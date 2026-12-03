import { useEffect, useState } from 'react'
import { t } from '../i18n/index.js'

/** Backend shu versiyada bo'lishi kerak (klinika-backend: config/VersionController.VERSION). */
export const EXPECTED_VERSION = '16.2'
export const EXPECTED_SCHEMA = 21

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
  return (
    <div className="backend-banner" role="alert">
      <div className="container">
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
      </div>
    </div>
  )
}
