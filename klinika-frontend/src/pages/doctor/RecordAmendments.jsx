import { useEffect, useState } from 'react'
import { doctorPanelApi } from '../../api/endpoints.js'
import Field from '../../components/Field.jsx'
import { formatDateTime } from '../../utils/format.js'
import { t } from '../../i18n/index.js'

/**
 * Tibbiy yozuvni tuzatish qoidasi: 24 soatgacha erkin, keyin faqat sababini yozib.
 * Tuzatishlar tarixi va avvalgi holatlar shu yerda ko'rinadi.
 */
export default function RecordAmendments({ appointmentId, meta, saved, amendReason, onReason, onError }) {
  const [revisions, setRevisions] = useState(null) // null: hali ochilmagan

  // Yangi tuzatish saqlansa, ochilgan avvalgi holatlar eskiradi
  useEffect(() => setRevisions(null), [meta.amendments.length])

  const showRevisions = async () => {
    try {
      setRevisions(await doctorPanelApi.recordRevisions(appointmentId))
    } catch (err) {
      onError(err.message)
    }
  }

  return (
    <>
      {meta.locked ? (
        <div className="amend-box">
          <p>
            <strong>{t("Karta yopilgan.")}</strong>{' '}{t("Yozuv yaratilganidan 24 soat o'tdi, endi uni faqat sababini ko'rsatib tuzatish mumkin. Avvalgi holati tarixda saqlanadi, bemor tuzatish kiritilganini ko'radi.")}
          </p>
          {!saved && (
            <Field label={t("Tuzatish sababi")} name="amendReason" as="textarea" rows={2} maxLength={500}
              placeholder={t("Masalan: tahlil natijasi bo'yicha tashxis aniqlashtirildi")}
              value={amendReason} onChange={(e) => onReason(e.target.value)} />
          )}
        </div>
      ) : meta.freeEditUntil && (
        <p className="muted small">
          {t("Yozuvni {0} gacha erkin tahrirlash mumkin. Keyin tuzatish uchun sabab yozish kerak bo'ladi.", { 0: formatDateTime(meta.freeEditUntil) })}
        </p>
      )}

      {meta.amendments.length > 0 && (
        <div className="amend-history">
          <p className="field-label">{t("Tuzatishlar tarixi")}</p>
          {revisions === null ? (
            <>
              <ul className="amendments">
                {meta.amendments.map((a, i) => (
                  <li key={i}>{formatDateTime(a.createdAt)}, {a.editedByName}: {a.reason}</li>
                ))}
              </ul>
              <button type="button" className="btn btn-ghost btn-sm" onClick={showRevisions}>
                {t("Avvalgi holatlarni ko'rish")}
              </button>
            </>
          ) : (
            <ul className="amendments">
              {revisions.map((r) => (
                <li key={r.id}>
                  {formatDateTime(r.createdAt)}, {r.editedByName}: {r.reason}
                  {r.before && (
                    <div className="revision-before">
                      <span className="muted small">{t("Tuzatishdan oldin:")}</span>
                      <div>{t("Tashxis: {0}{1}", { 0: r.before.diagnosis ?? '—', 1: r.before.icd10Code && ` (${r.before.icd10Code})` })}</div>
                      {r.before.complaints && <div>{t("Shikoyatlar: {0}", { 0: r.before.complaints })}</div>}
                      {r.before.recommendations && <div>{t("Tavsiyalar: {0}", { 0: r.before.recommendations })}</div>}
                      {r.before.items?.length > 0 && (
                        <div>{t("Retsept: {0}", { 0: r.before.items.map((i) => [i.drugName, i.dosage].filter(Boolean).join(' ')).join('; ') })}</div>
                      )}
                    </div>
                  )}
                </li>
              ))}
            </ul>
          )}
        </div>
      )}
    </>
  )
}
