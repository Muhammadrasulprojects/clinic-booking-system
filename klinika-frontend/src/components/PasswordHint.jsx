import { t } from '../i18n/index.js'

/** Yangi parol talablari (backenddagi PasswordPolicy bilan bir xil): yozayotganda bajarilganlari belgilanadi. */
export default function PasswordHint({ password }) {
  const rules = [
    { ok: password.length >= 8 && password.length <= 72, text: t('Kamida 8 ta belgi') },
    { ok: /\p{L}/u.test(password) && /\d/.test(password), text: t('Harf va raqam bo\'lsin') },
    { ok: new Set(password.toLowerCase()).size >= 4, text: t('Bir xil belgilar takrorlanmasin') },
  ]
  return (
    <ul className="password-rules" aria-live="polite">
      {rules.map((r) => (
        <li key={r.text} className={r.ok ? 'is-ok' : ''}>{r.text}</li>
      ))}
      <li className="muted">{t("Ismingiz, emailingiz yoki \"12345678\" kabi oddiy parol bo'lmasin")}</li>
    </ul>
  )
}
