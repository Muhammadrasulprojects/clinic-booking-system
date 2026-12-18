import { Link } from 'react-router-dom'
import { appointmentApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import { formatSum } from '../../utils/format.js'
import { t } from '../../i18n/index.js'

/** Bemor profilida (16.11): hisoblar qisqacha va to'liq sahifaga havola (hisob bo'lmasa ham ko'rinadi). */
export default function PaymentsSection() {
  const { data } = useLoad(() => appointmentApi.invoices(), [], 'my:invoices')
  const active = (data ?? []).filter((i) => i.status !== 'CANCELLED')
  const debt = active.reduce((sum, i) => sum + Math.max(Number(i.debt || 0), 0), 0)
  return (
    <section className="panel stack profile-section" id="payments" aria-labelledby="payments-title">
      <div>
        <h2 id="payments-title" className="h3">{t("Hisoblar va to'lovlar")}</h2>
        <p className="muted small">
          {data == null ? t("Yuklanmoqda") : active.length === 0 ? t("Hozircha hisoblar yo'q.")
            : debt > 0 ? t("{0} ta hisob, qarz: {1}", { 0: active.length, 1: formatSum(debt) })
              : t("{0} ta hisob, qarz yo'q", { 0: active.length })}
        </p>
      </div>
      <div><Link className="btn btn-ghost btn-sm" to="/my/payments">{t("Hisob-fakturalarni ochish")}</Link></div>
    </section>
  )
}
