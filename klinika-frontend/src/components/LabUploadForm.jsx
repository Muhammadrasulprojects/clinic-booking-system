import { useEffect, useId, useRef, useState } from 'react'
import Alert from './Alert.jsx'
import Icon from './Icon.jsx'
import { formatSize } from '../utils/format.js'
import { t } from '../i18n/index.js'

const MAX_SIZE = 10 * 1024 * 1024
const MAX_FILES = 10
const ACCEPT = 'application/pdf,image/jpeg,image/png'
// Telefon kamerasi rasmlari: katta bo'lsa brauzerning o'zida kichraytiriladi (sifat sezilmaydi, yuklash tezlashadi)
const SHRINK_OVER = 2.5 * 1024 * 1024
const MAX_SIDE = 2600

/**
 * Tahlil natijasini yuklash (16.12): nom (buyurtma nomi bilan oldindan to'ldiriladi), bir nechta fayl, sudrab
 * tashlash, telefonda kamera, katta rasmlarni avtomatik kichraytirish va har bir fayl holati.
 * upload(title, file, isLast) promise qaytaradi: bir nechta fayl ketma-ket yuboriladi, isLast — oxirgisi.
 */
export default function LabUploadForm({ upload, onDone, defaultTitle = '' }) {
  const id = useId()
  const [title, setTitle] = useState(defaultTitle)
  const [items, setItems] = useState([]) // { key, file, preview, state: ready|busy|done|error, error }
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  const [drag, setDrag] = useState(false)
  const inputRef = useRef(null)
  const cameraRef = useRef(null)

  // Ko'rinish uchun yaratilgan rasm havolalari xotirada qolib ketmasin
  useEffect(() => () => items.forEach((i) => i.preview && URL.revokeObjectURL(i.preview)), []) // eslint-disable-line react-hooks/exhaustive-deps

  const add = async (list) => {
    setError(null)
    const chosen = [...list]
    if (items.length + chosen.length > MAX_FILES) {
      setError(t("Bir martada {0} tagacha fayl yuklash mumkin", { 0: MAX_FILES }))
      return
    }
    const next = []
    for (const raw of chosen) {
      if (!/^(application\/pdf|image\/(jpeg|png|heic|heif|webp))$/.test(raw.type) && !/\.(pdf|jpe?g|png|heic)$/i.test(raw.name)) {
        setError(t("{0}: faqat PDF, JPG yoki PNG fayl yuklash mumkin", { 0: raw.name }))
        continue
      }
      const file = await shrink(raw)
      if (file.size > MAX_SIZE) {
        setError(t("Fayl hajmi 10 MB dan oshmasin (tanlangan fayl: {0})", { 0: formatSize(file.size) }))
        continue
      }
      next.push({
        key: `${file.name}-${file.size}-${Math.random()}`,
        file,
        shrunk: file !== raw,
        preview: file.type.startsWith('image/') ? URL.createObjectURL(file) : null,
        state: 'ready',
      })
    }
    setItems((old) => [...old, ...next])
  }

  const remove = (key) => setItems((old) => {
    const gone = old.find((i) => i.key === key)
    if (gone?.preview) URL.revokeObjectURL(gone.preview)
    return old.filter((i) => i.key !== key)
  })

  const submit = async (e) => {
    e.preventDefault()
    const pending = items.filter((i) => i.state !== 'done')
    if (!title.trim() || pending.length === 0) {
      setError(t("Tahlil nomini yozing va faylni tanlang"))
      return
    }
    setBusy(true)
    setError(null)
    const results = []
    for (let n = 0; n < pending.length; n += 1) {
      const item = pending[n]
      const name = pending.length > 1 ? `${title.trim()} (${n + 1}/${pending.length})` : title.trim()
      setItems((old) => old.map((i) => (i.key === item.key ? { ...i, state: 'busy', error: null } : i)))
      try {
        results.push(await upload(name, item.file, n === pending.length - 1))
        setItems((old) => old.map((i) => (i.key === item.key ? { ...i, state: 'done' } : i)))
      } catch (err) {
        setItems((old) => old.map((i) => (i.key === item.key ? { ...i, state: 'error', error: err.message } : i)))
        setError(t("{0} yuklanmadi: {1}", { 0: item.file.name, 1: err.message }))
        setBusy(false)
        return // qolganlari ro'yxatda qoladi: "Yuklash" yana bosilsa, davom etadi
      }
    }
    setBusy(false)
    onDone(results.length === 1 ? results[0] : results)
  }

  const left = items.filter((i) => i.state !== 'done').length

  return (
    <form className="lab-upload" onSubmit={submit} noValidate>
      <div className="field">
        <label htmlFor={`${id}-title`}>{t("Tahlil nomi")}</label>
        <input id={`${id}-title`} value={title} maxLength={140} placeholder={t("Masalan, umumiy qon tahlili")}
          onChange={(e) => setTitle(e.target.value)} />
      </div>

      <div
        className={`dropzone${drag ? ' is-drag' : ''}`}
        onDragOver={(e) => { e.preventDefault(); setDrag(true) }}
        onDragLeave={() => setDrag(false)}
        onDrop={(e) => { e.preventDefault(); setDrag(false); add(e.dataTransfer.files) }}
      >
        <Icon name="download" className="icon dropzone-icon" />
        <p className="dropzone-title">{t("Faylni shu yerga tashlang yoki tanlang")}</p>
        <p className="muted small">{t("PDF, JPG yoki PNG, har biri 10 MB gacha, bir martada {0} tagacha", { 0: MAX_FILES })}</p>
        <div className="row-actions dropzone-actions">
          <button type="button" className="btn btn-ghost btn-sm" onClick={() => inputRef.current?.click()}>{t("Fayl tanlash")}</button>
          <button type="button" className="btn btn-ghost btn-sm only-touch" onClick={() => cameraRef.current?.click()}>{t("Kamerada suratga olish")}</button>
        </div>
        <input id={`${id}-file`} ref={inputRef} type="file" accept={ACCEPT} multiple className="visually-hidden" tabIndex={-1}
          aria-label={t("Fayl (PDF, JPG yoki PNG, 10 MB gacha)")} onChange={(e) => { add(e.target.files); e.target.value = '' }} />
        <input ref={cameraRef} type="file" accept="image/*" capture="environment" className="visually-hidden" tabIndex={-1}
          aria-hidden="true" onChange={(e) => { add(e.target.files); e.target.value = '' }} />
      </div>

      {items.length > 0 && (
        <ul className="upload-list">
          {items.map((i) => (
            <li key={i.key} className={`upload-item is-${i.state}`}>
              {i.preview ? <img src={i.preview} alt="" className="upload-thumb" /> : <span className="upload-thumb upload-pdf" aria-hidden="true">PDF</span>}
              <span className="upload-meta">
                <strong>{i.file.name}</strong>
                <span className="muted small">
                  {formatSize(i.file.size)}
                  {i.shrunk && ` · ${t("kichraytirildi")}`}
                  {i.state === 'busy' && ` · ${t("Yuklanmoqda")}`}
                  {i.state === 'done' && ` · ${t("Yuklandi")}`}
                </span>
                {i.error && <span className="field-error">{i.error}</span>}
              </span>
              {i.state === 'done' ? <span className="upload-ok" aria-label={t("Yuklandi")}>✓</span>
                : i.state === 'busy' ? <span className="upload-spin" aria-hidden="true" />
                  : (
                    <button type="button" className="icon-btn" aria-label={t("Olib tashlash")} title={t("Olib tashlash")}
                      disabled={busy} onClick={() => remove(i.key)}>×</button>
                  )}
            </li>
          ))}
        </ul>
      )}

      <Alert>{error}</Alert>
      <div>
        <button type="submit" className="btn btn-primary btn-sm" disabled={busy || left === 0}>
          {busy ? t("Yuklanmoqda") : left > 1 ? t("{0} ta faylni yuklash", { 0: left }) : t("Yuklash")}
        </button>
      </div>
    </form>
  )
}

/** Katta rasmni JPEG'ga qayta siqadi (eng uzun tomoni 2600 px). PDF va kichik fayllar o'zgarmaydi. */
async function shrink(file) {
  if (!file.type.startsWith('image/') || file.size <= SHRINK_OVER || typeof createImageBitmap !== 'function') return file
  try {
    const bitmap = await createImageBitmap(file)
    const scale = Math.min(1, MAX_SIDE / Math.max(bitmap.width, bitmap.height))
    const canvas = document.createElement('canvas')
    canvas.width = Math.round(bitmap.width * scale)
    canvas.height = Math.round(bitmap.height * scale)
    canvas.getContext('2d').drawImage(bitmap, 0, 0, canvas.width, canvas.height)
    bitmap.close?.()
    const blob = await new Promise((resolve) => canvas.toBlob(resolve, 'image/jpeg', 0.86))
    if (!blob || blob.size >= file.size) return file
    return new File([blob], file.name.replace(/\.[^.]+$/, '') + '.jpg', { type: 'image/jpeg', lastModified: file.lastModified })
  } catch {
    return file // brauzer bu formatni ocholmadi (masalan, HEIC): server o'zi tekshiradi
  }
}
