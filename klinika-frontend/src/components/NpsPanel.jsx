import Kpi from './Kpi.jsx'
import EmptyState from './EmptyState.jsx'
import { formatDateTime } from '../utils/format.js'
import { t } from '../i18n/index.js'

/** NPS ko'rsatkichlari. data: backend Summary. showDoctors: shifokorlar jadvali (faqat admin uchun). */
export default function NpsPanel({ data, showDoctors }) {
  if (data.count === 0) {
    return <EmptyState title={t("Bu davrda baholar yo'q")}>{t("Bemorlar tugagan qabulni 0 dan 10 gacha baholaydi.")}</EmptyState>
  }
  const max = Math.max(1, ...data.distribution)
  const tone = data.nps >= 50 ? 'good' : data.nps >= 0 ? 'mid' : 'bad'

  return (
    <>
      <dl className="kpis">
        <Kpi label={t("Tavsiya indeksi (NPS)")} value={data.nps > 0 ? `+${data.nps}` : data.nps}
          hint={t("tavsiya qiladiganlar ulushi minus norozilar ulushi, %")} wide />
        <Kpi label={t("O'rtacha baho")} value={data.average.toFixed(1)} hint={t("10 balldan")} />
        <Kpi label={t("Javoblar")} value={data.count} />
      </dl>
      <div className={`nps-split nps-${tone}`}>
        <span>{t("Tavsiya qiladi (9–10):")}{' '}<strong>{data.promoters}</strong></span>
        <span>{t("Neytral (7–8):")}{' '}<strong>{data.passives}</strong></span>
        <span>{t("Norozi (0–6):")}{' '}<strong>{data.detractors}</strong></span>
      </div>
      <section className="panel">
        <h2 className="h3">{t("Baholar taqsimoti")}</h2>
        <div className="nps-dist" role="img" aria-label={t("Baholar taqsimoti")}>
          {data.distribution.map((n, score) => (
            <div key={score} className="nps-col" title={t("{0}: {1} ta", { 0: score, 1: n })}>
              <span className="nps-count">{n || ''}</span>
              <div className={`nps-bar ${score >= 9 ? 'is-good' : score >= 7 ? 'is-mid' : 'is-bad'}`}
                style={{ height: `${(n / max) * 100}%` }} />
              <span className="nps-score">{score}</span>
            </div>
          ))}
        </div>
      </section>
      {showDoctors && data.byDoctor.length > 0 && (
        <div className="table-wrap">
          <table className="table">
            <thead><tr><th>{t("Shifokor")}</th><th className="num">{t("Javoblar")}</th><th className="num">{t("O'rtacha")}</th><th className="num">NPS</th></tr></thead>
            <tbody>
              {data.byDoctor.map((d) => (
                <tr key={d.doctorId}>
                  <td>{d.doctorName}<div className="muted small">{t(d.specialty)}</div></td>
                  <td className="num">{d.count}</td>
                  <td className="num">{d.average.toFixed(1)}</td>
                  <td className="num"><strong>{d.nps > 0 ? `+${d.nps}` : d.nps}</strong></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {data.comments.length > 0 && (
        <section className="panel">
          <h2 className="h3">{t("So'nggi izohlar")}</h2>
          <ul className="nps-comments">
            {data.comments.map((c, i) => (
              <li key={i}>
                <span className={`badge ${c.score >= 9 ? 'badge-confirmed' : c.score >= 7 ? 'badge-pending' : 'badge-danger'}`}>{c.score}</span>
                <div>
                  <p>{c.comment}</p>
                  <span className="muted small">{showDoctors && `${c.doctorName}, `}{formatDateTime(c.createdAt)}</span>
                </div>
              </li>
            ))}
          </ul>
        </section>
      )}
    </>
  )
}
