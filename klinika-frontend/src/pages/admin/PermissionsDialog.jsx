import { useEffect, useState } from 'react'
import { adminApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Alert from '../../components/Alert.jsx'
import Modal from '../../components/Modal.jsx'
import { t } from '../../i18n/index.js'

/** Backenddagi Permission bilan bir xil. */

const PERMISSIONS = {
  APPOINTMENTS: { label: t("Qabullar"), hint: t("Qabulga yozish, bekor qilish, \"Keldi\" belgilash, yangi bemor qo'shish, tahlil faylini yuklash") },
  CASH: { label: t("Kassa"), hint: t("Hisob ochish, to'lov qabul qilish, smena va kunlik kassa hisoboti") },
  REFUNDS: { label: t("Pulni qaytarish"), hint: t("To'lovni va sotilgan paketni qaytarish") },
  PACKAGES: { label: t("Paket sotish"), hint: t("Davolash paketlarini sotish") },
  CRM: { label: t("Mijozlar (CRM)"), hint: t("Bemorlarga qo'ng'iroq va xabarlar") },
  STOCK: { label: t("Ombor"), hint: t("Registrator: to'liq boshqaruv. Shifokor: bemorga dori berish") },
  REPORTS: { label: t("Hisobotlar"), hint: t("Rahbar hisoboti, statistika va moliyaviy hisobotlar (ish haqisiz)") },
}

/** Xodimning qo'shimcha ruxsatlari (kassa, hisobot, ombor va h.k.). */
export function PermissionsDialog({ user, onClose, onSaved }) {
  const { data, error } = useLoad(() => adminApi.permissions(user.id), [user.id])
  const [chosen, setChosen] = useState(null)
  const [busy, setBusy] = useState(false)
  const [saveError, setSaveError] = useState(null)

  useEffect(() => {
    if (data) setChosen(new Set(data.items.filter((i) => i.enabled).map((i) => i.permission)))
  }, [data])

  const toggle = (p) => {
    const next = new Set(chosen)
    if (next.has(p)) next.delete(p)
    else next.add(p)
    setChosen(next)
  }

  const save = async (reset) => {
    setBusy(true)
    setSaveError(null)
    try {
      const res = await adminApi.setPermissions(user.id, reset ? null : [...chosen])
      onSaved(res.custom)
    } catch (err) {
      setSaveError(err.message)
      setBusy(false)
    }
  }

  return (
    <Modal
      title={t("{0}: ruxsatlar", { 0: user.fullName })}
      onClose={onClose}
      footer={
        <>
          <button type="button" className="btn btn-ghost" disabled={busy || !data?.custom} onClick={() => save(true)}>
            {t("Standartga qaytarish")}
          </button>
          <button type="button" className="btn btn-primary" disabled={busy || !chosen} onClick={() => save(false)}>
            {busy ? t("Saqlanmoqda") : t("Saqlash")}
          </button>
        </>
      }
    >
      <div className="stack">
        <p className="muted small">
          {t("O'zgarish darhol kuchga kiradi, xodim qayta kirishi shart emas. Ruxsat olib tashlansa, menyudagi bo'lim yashiriladi va server ham amalni rad etadi.")}
        </p>
        <Alert>{error?.message || saveError}</Alert>
        {data && chosen && (
          <ul className="perm-list">
            {data.items.map((i) => (
              <li key={i.permission}>
                <label className="checkbox">
                  <input type="checkbox" checked={chosen.has(i.permission)} onChange={() => toggle(i.permission)} />
                  <span>
                    <strong>{PERMISSIONS[i.permission]?.label ?? i.permission}</strong>
                    {i.byDefault && <span className="muted small"> · {t("standart")}</span>}
                    <span className="perm-hint">{PERMISSIONS[i.permission]?.hint}</span>
                  </span>
                </label>
              </li>
            ))}
          </ul>
        )}
      </div>
    </Modal>
  )
}
