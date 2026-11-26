import { useRef, useState } from 'react'
import Alert from './Alert.jsx'
import { formatSize } from '../utils/format.js'
import { t } from '../i18n/index.js'

const MAX_SIZE = 10 * 1024 * 1024
const ACCEPT = 'application/pdf,image/jpeg,image/png'

/** Tahlil natijasini yuklash: nom va fayl. upload(title, file) promise qaytaradi. */
export default function LabUploadForm({ upload, onDone }) {
  const [title, setTitle] = useState('')
  const [file, setFile] = useState(null)
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  const inputRef = useRef(null)

  const pick = (e) => {
    const chosen = e.target.files[0] ?? null
    setError(null)
    // Server ham tekshiradi, lekin katta faylni yuborib, keyin rad javob olgandan ko'ra oldindan aytgan yaxshi
    if (chosen && chosen.size > MAX_SIZE) {
      setError(t("Fayl hajmi 10 MB dan oshmasin (tanlangan fayl: {0})", { 0: formatSize(chosen.size) }))
      e.target.value = ''
      setFile(null)
      return
    }
    setFile(chosen)
  }

  const submit = async (e) => {
    e.preventDefault()
    if (!title.trim() || !file) {
      setError(t("Tahlil nomini yozing va faylni tanlang"))
      return
    }
    setBusy(true)
    setError(null)
    try {
      const result = await upload(title.trim(), file)
      setTitle('')
      setFile(null)
      if (inputRef.current) inputRef.current.value = ''
      onDone(result)
    } catch (err) {
      setError(err.message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <form className="lab-upload" onSubmit={submit} noValidate>
      <div className="field">
        <label htmlFor="lab-title">{t("Tahlil nomi")}</label>
        <input id="lab-title" value={title} maxLength={150} placeholder={t("Masalan, umumiy qon tahlili")}
          onChange={(e) => setTitle(e.target.value)} />
      </div>
      <div className="field">
        <label htmlFor="lab-file">{t("Fayl (PDF, JPG yoki PNG, 10 MB gacha)")}</label>
        <input id="lab-file" type="file" accept={ACCEPT} ref={inputRef} onChange={pick} />
      </div>
      <Alert>{error}</Alert>
      <div>
        <button type="submit" className="btn btn-primary btn-sm" disabled={busy}>
          {busy ? t("Yuklanmoqda") : t("Yuklash")}
        </button>
      </div>
    </form>
  )
}
