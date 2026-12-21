import { useEffect, useRef, useState } from 'react'
import { adminApi, specialtyApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Avatar from '../../components/Avatar.jsx'
import Pagination from '../../components/Pagination.jsx'
import Loading from '../../components/Loading.jsx'
import Alert from '../../components/Alert.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import Field from '../../components/Field.jsx'
import PhoneField from '../../components/PhoneField.jsx'
import Modal from '../../components/Modal.jsx'
import ConfirmDialog from '../../components/ConfirmDialog.jsx'
import ServicesDialog from './ServicesDialog.jsx'
import DoctorScheduleDialog from './DoctorScheduleDialog.jsx'
import { t } from '../../i18n/index.js'

export default function AdminDoctorsPage() {
  const [search, setSearch] = useState('')
  const [q, setQ] = useState('')
  const [page, setPage] = useState(0)
  const [editing, setEditing] = useState(null) // null | 'new' | doctor
  const [toDeactivate, setToDeactivate] = useState(null)
  const [servicesFor, setServicesFor] = useState(null)
  const [scheduleFor, setScheduleFor] = useState(null)
  const { data: rooms } = useLoad(() => adminApi.rooms(), [], 'admin:rooms')
  const [notice, setNotice] = useState(null)
  const { data: specialties } = useLoad(() => specialtyApi.list(), [], 'specialties')
  const { data, error, loading, reload } = useLoad(() => adminApi.doctors({ q, page, size: 20 }), [q, page], 'admin:doctors')

  useEffect(() => {
    const timer = setTimeout(() => {
      setQ(search.trim())
      setPage(0)
    }, 300)
    return () => clearTimeout(timer)
  }, [search])

  const onSaved = (doctor, isNew, photoError) => {
    setEditing(null)
    const done = isNew ? t("{0} qo'shildi", { 0: doctor.fullName }) : t("{0} ma'lumotlari saqlandi", { 0: doctor.fullName })
    setNotice(photoError
      ? `${done}. ${t("Lekin rasm yuklanmadi: {0}. \"Tahrirlash\" orqali qaytadan yuklang.", { 0: photoError })}`
      : done)
    reload()
  }

  return (
    <div className="container page">
      <div className="page-head">
        <h1>{t("Shifokorlar")}</h1>
        <button type="button" className="btn btn-primary" onClick={() => setEditing('new')}>
          {t("Shifokor qo'shish")}
        </button>
      </div>

      <div className="filters">
        <Field label={t("Ism bo'yicha qidirish")} name="search" type="search" value={search} onChange={(e) => setSearch(e.target.value)} />
      </div>

      <Alert tone="success" onClose={() => setNotice(null)}>{notice}</Alert>
      <Alert>{error?.message}</Alert>

      {loading && !data ? (
        <Loading />
      ) : data?.content.length === 0 ? (
        <EmptyState title={t("Shifokorlar topilmadi")} />
      ) : (
        <div className={`table-wrap${loading ? ' is-refreshing' : ''}`}>
          <table className="table">
            <thead>
              <tr>
                <th>{t("Shifokor")}</th>
                <th>{t("Mutaxassislik")}</th>
                <th>{t("Xona")}</th>
                <th>{t("Holat")}</th>
                <th><span className="visually-hidden">{t("Amallar")}</span></th>
              </tr>
            </thead>
            <tbody>
              {data?.content.map((d) => (
                <tr key={d.id} className={d.active ? '' : 'is-off'}>
                  <td>
                    <div className="person-cell">
                      <Avatar name={d.fullName} src={d.photoUrl} size="sm" />
                      <div>
                        {d.fullName}
                        <div className="muted small">{d.phone ?? t("Telefon yo'q")}</div>
                      </div>
                    </div>
                  </td>
                  <td>{t(d.specialty.name)}</td>
                  <td>{d.room ?? '—'}</td>
                  <td>{d.active ? t("Faol") : t("Faolsizlantirilgan")}</td>
                  <td className="table-actions">
                    <button type="button" className="btn btn-ghost btn-sm" onClick={() => setServicesFor(d)}>
                      {t("Xizmatlar")}
                    </button>
                    <button type="button" className="btn btn-ghost btn-sm" onClick={() => setScheduleFor(d)}>
                      {t("Jadval")}
                    </button>
                    <button type="button" className="btn btn-ghost btn-sm" onClick={() => setEditing(d)}>
                      {t("Tahrirlash")}
                    </button>
                    {d.active && (
                      <button type="button" className="btn btn-ghost btn-sm text-danger" onClick={() => setToDeactivate(d)}>
                        {t("Faolsizlantirish")}
                      </button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {data && <Pagination page={data.page} totalPages={data.totalPages} onChange={setPage} />}

      {servicesFor && <ServicesDialog doctor={servicesFor} onClose={() => setServicesFor(null)} />}
      {scheduleFor && <DoctorScheduleDialog doctor={scheduleFor} onClose={() => setScheduleFor(null)} />}

      {editing && (
        <DoctorForm
          doctor={editing === 'new' ? null : editing}
          specialties={specialties ?? []}
          rooms={rooms ?? []}
          onClose={() => setEditing(null)}
          onSaved={onSaved}
        />
      )}

      {toDeactivate && (
        <ConfirmDialog
          title={t("Shifokorni faolsizlantirish")}
          confirmText={t("Faolsizlantirish")}
          danger
          onClose={() => setToDeactivate(null)}
          onConfirm={async () => {
            await adminApi.deactivateDoctor(toDeactivate.id)
            setNotice(t("{0} faolsizlantirildi", { 0: toDeactivate.fullName }))
            reload()
          }}
        >
          {t("{0} saytdagi ro'yxatdan olib tashlanadi va tizimga kira olmaydi. Uning kelgusi barcha qabullari bekor qilinadi. O'tgan qabullar tarixi saqlanib qoladi.", { 0: toDeactivate.fullName })}
        </ConfirmDialog>
      )}
    </div>
  )
}

function DoctorForm({ doctor, specialties, rooms, onClose, onSaved }) {
  const isNew = !doctor
  const [form, setForm] = useState({
    email: '',
    password: '',
    fullName: doctor?.fullName ?? '',
    phone: doctor?.phone ?? '',
    specialtyId: doctor?.specialty.id ?? specialties[0]?.id ?? '',
    experienceYears: doctor?.experienceYears ?? 0,
    slotMinutes: doctor?.slotMinutes ?? 30,
    roomId: doctor?.roomId ?? '',
    consultationPrice: 150000,
    bio: doctor?.bio ?? '',
  })
  // 16.9: rasm kompyuter yoki telefondan yuklanadi (havola yozish shart emas)
  const [photo, setPhoto] = useState({ blob: null, preview: doctor?.photoUrl ?? null, removed: false })
  const [photoError, setPhotoError] = useState(null)
  const fileRef = useRef(null)
  useEffect(() => () => {
    if (photo.blob && photo.preview) URL.revokeObjectURL(photo.preview)
  }, [photo])
  const [error, setError] = useState(null)
  const [fieldErrors, setFieldErrors] = useState({})
  const [busy, setBusy] = useState(false)

  const onChange = (e) => setForm({ ...form, [e.target.name]: e.target.value })

  const pickPhoto = async (e) => {
    const file = e.target.files?.[0]
    e.target.value = '' // xuddi shu faylni qayta tanlash ham ishlasin
    if (!file) return
    setPhotoError(null)
    if (!file.type.startsWith('image/')) return setPhotoError(t('Rasm faylini tanlang (JPG yoki PNG)'))
    if (file.size > 20 * 1024 * 1024) return setPhotoError(t('Rasm hajmi 20 MB dan oshmasin'))
    try {
      const blob = await squarePhoto(file)
      setPhoto({ blob, preview: URL.createObjectURL(blob), removed: false })
    } catch {
      setPhotoError(t("Bu rasmni ochib bo'lmadi. JPG yoki PNG rasm tanlang"))
    }
  }

  const removePhoto = () => {
    setPhotoError(null)
    setPhoto({ blob: null, preview: null, removed: true })
  }

  const submit = async (e) => {
    e.preventDefault()
    setBusy(true)
    setError(null)
    setFieldErrors({})
    const payload = {
      fullName: form.fullName,
      phone: form.phone.trim() === '+998' ? null : form.phone.trim() || null,
      specialtyId: Number(form.specialtyId),
      experienceYears: Number(form.experienceYears),
      slotMinutes: Number(form.slotMinutes),
      roomId: form.roomId ? Number(form.roomId) : null,
      photoUrl: doctor?.photoUrl ?? null, // rasm alohida so'rov bilan (pastda) yuklanadi yoki o'chiriladi
      bio: form.bio || null,
    }
    try {
      const saved = isNew
        ? await adminApi.createDoctor({
            ...payload,
            email: form.email,
            password: form.password,
            consultationPrice: Number(form.consultationPrice),
          })
        : await adminApi.updateDoctor(doctor.id, payload)
      // Ma'lumotlar saqlandi; endi rasm. U yuklanmasa ham shifokor saqlangan bo'ladi (xabarda aytiladi)
      let photoFailed = null
      try {
        if (photo.blob) await adminApi.uploadDoctorPhoto(saved.id, photo.blob)
        else if (photo.removed && doctor?.photoUrl) await adminApi.removeDoctorPhoto(saved.id)
      } catch (err) {
        photoFailed = err.message
      }
      onSaved(saved, isNew, photoFailed)
    } catch (err) {
      setError(err.message)
      setFieldErrors(err.fieldErrors ?? {})
      setBusy(false)
    }
  }

  return (
    <Modal
      title={isNew ? t("Yangi shifokor qo'shish") : t("Shifokorni tahrirlash")}
      onClose={onClose}
      footer={
        <>
          <button type="button" className="btn btn-ghost" onClick={onClose}>
            {t("Ortga")}
          </button>
          <button type="submit" form="doctor-form" className="btn btn-primary" disabled={busy}>
            {busy ? t("Saqlanmoqda") : isNew ? t("Shifokorni qo'shish") : t("Saqlash")}
          </button>
        </>
      }
    >
      <form id="doctor-form" className="form-grid" onSubmit={submit} noValidate>
        <Alert>{error}</Alert>
        <div className="photo-field span-2">
          <Avatar name={form.fullName || '?'} src={photo.preview} size="xl" />
          <div className="photo-field-text">
            <strong>{t('Rasm')}</strong>
            <p className="muted small">{t("Kompyuter yoki telefondan tanlang: rasm kvadrat qilib qirqiladi, yuz tepada bo'lsin.")}</p>
            <div className="row-actions">
              <button type="button" className="btn btn-ghost btn-sm" onClick={() => fileRef.current?.click()}>
                {photo.preview ? t('Boshqa rasm tanlash') : t('Rasm yuklash')}
              </button>
              {photo.preview && (
                <button type="button" className="btn btn-ghost btn-sm text-danger" onClick={removePhoto}>
                  {t('Rasmni olib tashlash')}
                </button>
              )}
            </div>
            <input ref={fileRef} type="file" accept="image/jpeg,image/png,image/webp,image/*" className="visually-hidden"
              tabIndex={-1} aria-label={t('Rasm yuklash')} data-testid="doctor-photo-input" onChange={pickPhoto} />
            {photoError && <p className="field-error">{photoError}</p>}
            {photo.blob && <p className="muted small">{t('Rasm "Saqlash" bosilganda yuklanadi.')}</p>}
          </div>
        </div>
        {isNew && (
          <>
            <Field label={t("Email (login)")} name="email" type="email" value={form.email} onChange={onChange} error={fieldErrors.email} />
            <Field label={t("Boshlang'ich parol")} name="password" type="text" value={form.password} onChange={onChange}
              error={fieldErrors.password} hint={t("Kamida 8 ta belgi. Shifokorga yetkazing.")} />
          </>
        )}
        <Field label={t("Ism va familiya")} name="fullName" value={form.fullName} onChange={onChange} error={fieldErrors.fullName} />
        <PhoneField value={form.phone} onChange={onChange} error={fieldErrors.phone} hint={t("Ixtiyoriy")} />
        <Field label={t("Mutaxassislik")} name="specialtyId" as="select" value={form.specialtyId} onChange={onChange} error={fieldErrors.specialtyId}>
          {specialties.map((s) => (
            <option key={s.id} value={s.id}>
              {t(s.name)}
            </option>
          ))}
        </Field>
        <Field label={t("Tajriba (yil)")} name="experienceYears" type="number" min={0} max={70} value={form.experienceYears}
          onChange={onChange} error={fieldErrors.experienceYears} />
        <Field label={t("Jadval qadami (daqiqa)")} name="slotMinutes" type="number" min={10} max={240} step={5}
          value={form.slotMinutes} onChange={onChange} error={fieldErrors.slotMinutes}
          hint={t("Qabullar shu oraliqda boshlanadi: 09:00, 09:30 va hokazo")} />
        <Field label={t("Xona")} name="roomId" as="select" value={form.roomId} onChange={onChange} error={fieldErrors.roomId}
          hint={t("Yangi xona \"Sozlamalar\" sahifasida qo'shiladi")}>
          <option value="">{t("Biriktirilmagan")}</option>
          {rooms.map((r) => (
            <option key={r.id} value={r.id}>
              {r.name}{r.description ? ` (${r.description})` : ''}
            </option>
          ))}
        </Field>
        {isNew && (
          <Field label={t("Konsultatsiya narxi (so'm)")} name="consultationPrice" type="number" min={0} step={1000}
            value={form.consultationPrice} onChange={onChange} error={fieldErrors.consultationPrice}
            hint={t("Boshqa xizmatlarni keyin \"Xizmatlar\" tugmasi orqali qo'shasiz")} />
        )}
        <Field label={t("Shifokor haqida")} name="bio" as="textarea" value={form.bio} onChange={onChange}
          error={fieldErrors.bio} className="span-2" />
      </form>
    </Modal>
  )
}

/**
 * Rasmni brauzerning o'zida kvadrat qilib kichraytiradi (600x600 JPEG, ~60-150 KB). Telefon rasmi bir necha MB
 * bo'lsa ham tez yuklanadi, ichidagi EXIF ma'lumotlari (masalan, suratga olingan joy) serverga bormaydi.
 * Tik (portret) rasmda yuqori qismi olinadi: odatda yuz shu yerda bo'ladi.
 */
export async function squarePhoto(file, size = 600) {
  const bitmap = await createImageBitmap(file)
  const side = Math.min(bitmap.width, bitmap.height)
  const sx = (bitmap.width - side) / 2
  const sy = bitmap.height > bitmap.width ? (bitmap.height - side) * 0.2 : (bitmap.height - side) / 2
  const out = Math.min(size, side)
  const canvas = document.createElement('canvas')
  canvas.width = out
  canvas.height = out
  const ctx = canvas.getContext('2d')
  ctx.fillStyle = '#ffffff' // shaffof PNG qora fonga aylanmasin
  ctx.fillRect(0, 0, out, out)
  ctx.imageSmoothingQuality = 'high'
  ctx.drawImage(bitmap, sx, sy, side, side, 0, 0, out, out)
  bitmap.close?.()
  return new Promise((resolve, reject) => {
    canvas.toBlob((blob) => (blob ? resolve(blob) : reject(new Error('toBlob'))), 'image/jpeg', 0.86)
  })
}
