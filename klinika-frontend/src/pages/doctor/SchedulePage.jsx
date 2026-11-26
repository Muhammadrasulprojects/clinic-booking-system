import { useState } from 'react'
import { doctorPanelApi } from '../../api/endpoints.js'
import ScheduleEditor from '../../components/ScheduleEditor.jsx'
import TimeOffRequestSection from './TimeOffRequestSection.jsx'
import MyRequests from './MyRequests.jsx'
import { t } from '../../i18n/index.js'

export default function SchedulePage() {
  const [key, setKey] = useState(0)
  const bump = () => setKey((k) => k + 1)
  return (
    <div className="container page narrow">
      <h1>{t("Ish jadvali")}</h1>
      <p className="muted measure">
        {t("Jadval va ta'tilni faqat administrator o'zgartiradi. Pastda hozirgi jadvalingiz turibdi: kerakli o'zgarishni belgilab, so'rov yuboring. Administrator tasdiqlagach jadval yangilanadi va sizga xabar keladi.")}
      </p>
      <div className="panel">
        <ScheduleEditor api={doctorPanelApi} requestMode onSaved={bump} />
      </div>
      <TimeOffRequestSection onSent={bump} />
      <MyRequests refreshKey={key} />
    </div>
  )
}
