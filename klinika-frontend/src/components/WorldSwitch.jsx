import { useReportDemo } from '../utils/reportWorld.js'
import { t } from '../i18n/index.js'

/**
 * Hisobot va jurnal: haqiqiy klinika yoki demo akkauntlar dunyosi. Demo amallar haqiqiy hisobotga hech qachon
 * kirmaydi; ularni shu yerda alohida ko'rish mumkin.
 */
export default function WorldSwitch() {
  const [demo, setDemo] = useReportDemo()
  return (
    <div className="world-switch">
      <div className="segmented" role="radiogroup" aria-label={t("Qaysi ma'lumot")}>
        <button type="button" role="radio" aria-checked={!demo} className={!demo ? 'is-active' : ''} onClick={() => setDemo(false)}>
          {t("Haqiqiy klinika")}
        </button>
        <button type="button" role="radio" aria-checked={demo} className={demo ? 'is-active' : ''} onClick={() => setDemo(true)}>
          {t("Demo")}
        </button>
      </div>
      {demo && <p className="small world-switch-note">{t("Demo akkauntlar (\"Demo sifatida kirish\") qilgan amallar. Ular haqiqiy hisobotga kirmaydi.")}</p>}
    </div>
  )
}
