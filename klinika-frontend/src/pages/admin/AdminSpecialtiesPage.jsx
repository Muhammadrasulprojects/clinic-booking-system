import { adminApi, specialtyApi } from '../../api/endpoints.js'
import CatalogSection from './CatalogSection.jsx'

const specialties = {
  list: () => specialtyApi.list(),
  create: (item) => specialtyApi.create(item.name),
  update: (id, item) => specialtyApi.update(id, item.name),
  remove: (id) => specialtyApi.remove(id),
}

const rooms = {
  list: () => adminApi.rooms(),
  create: (item) => adminApi.createRoom(item),
  update: (id, item) => adminApi.updateRoom(id, item),
  remove: (id) => adminApi.removeRoom(id),
}

/** Klinika ma'lumotnomalari: mutaxassisliklar va xonalar. */
export default function AdminSpecialtiesPage() {
  return (
    <div className="container page narrow">
      <h1>Sozlamalar</h1>
      <CatalogSection
        title="Mutaxassisliklar"
        itemName="mutaxassislik"
        placeholder="Masalan, Urolog"
        deleteHint="Mutaxassislikka shifokor biriktirilgan bo'lsa, tizim o'chirishga ruxsat bermaydi."
        api={specialties}
      />
      <CatalogSection
        title="Xonalar"
        itemName="xona"
        placeholder="Raqami, masalan 204"
        descriptionPlaceholder="Izoh, masalan 2-qavat"
        deleteHint="Xonaga shifokor biriktirilgan bo'lsa, avval shifokorning xonasini o'zgartiring."
        api={rooms}
      />
    </div>
  )
}
