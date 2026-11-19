import { doctorPanelApi } from '../../api/endpoints.js'
import ScheduleEditor from '../../components/ScheduleEditor.jsx'
import TimeOffSection from './TimeOffSection.jsx'

export default function SchedulePage() {
  return (
    <div className="container page narrow">
      <h1>Ish jadvali</h1>
      <p className="muted measure">
        Qaysi kunlari va soat nechadan nechagacha ishlashingizni belgilang. Bemorlar faqat shu vaqt oralig'idagi bo'sh
        vaqtlarga yoziladi. Allaqachon band qilingan qabullar o'zgarmaydi.
      </p>
      <div className="panel">
        <ScheduleEditor api={doctorPanelApi} />
      </div>
      <TimeOffSection />
    </div>
  )
}
