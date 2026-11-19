import { useCallback, useEffect, useRef, useState } from 'react'
import Modal from './Modal.jsx'
import Alert from './Alert.jsx'
import { formatDateTime } from '../utils/format.js'
import { t } from '../i18n/index.js'

/**
 * Qabul bo'yicha bemor va shifokor yozishmasi. api: { chat(id), sendChat(id, body) }.
 * Ochiq turganda har 15 soniyada yangilanadi. translate=false bo'lsa (shifokor paneli), matnlar o'zbekcha qoladi.
 */
export default function ChatDialog({ appointment, api, onClose, onRead, translate = true }) {
  const tr = translate ? t : (s) => s
  const [thread, setThread] = useState(null)
  const [text, setText] = useState('')
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  const listRef = useRef(null)
  // api va onRead har renderda yangi obyekt bo'lib keladi: ularni ref'da saqlaymiz, aks holda
  // effekt har renderda qayta ishga tushib, serverga to'xtovsiz so'rov ketadi.
  const apiRef = useRef(api)
  const onReadRef = useRef(onRead)
  apiRef.current = api
  onReadRef.current = onRead

  const load = useCallback(async () => {
    try {
      const result = await apiRef.current.chat(appointment.id)
      setThread(result)
      onReadRef.current?.()
    } catch (err) {
      setError(err.message)
    }
  }, [appointment.id])

  useEffect(() => {
    load()
    const timer = setInterval(load, 15000)
    return () => clearInterval(timer)
  }, [load])

  useEffect(() => {
    listRef.current?.scrollTo({ top: listRef.current.scrollHeight })
  }, [thread?.messages.length])

  const send = async (e) => {
    e?.preventDefault()
    if (!text.trim()) return
    setBusy(true)
    setError(null)
    try {
      setThread(await apiRef.current.sendChat(appointment.id, text.trim()))
      setText('')
    } catch (err) {
      setError(err.message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal title={`${tr('Yozishma')}: ${thread?.withName ?? appointment.doctorName ?? appointment.patientName}`} onClose={onClose}>
      <div className="chat">
        <p className="muted small">
          {tr("Bu shoshilinch yordam kanali emas. Shoshilinch holatda 103 ga qo'ng'iroq qiling.")}
          {thread?.open && <> {tr('Yozish {date} gacha mumkin.', { date: formatDateTime(thread.closesAt) })}</>}
        </p>
        <Alert>{error}</Alert>
        <div className="chat-list" ref={listRef} aria-live="polite">
          {thread && thread.messages.length === 0 && <p className="muted chat-empty">{tr("Hali xabarlar yo'q.")}</p>}
          {thread?.messages.map((m) => (
            <div key={m.id} className={`chat-msg${m.mine ? ' is-mine' : ''}`}>
              <p>{m.body}</p>
              <span className="muted small">{formatDateTime(m.createdAt)}{m.mine && m.read && ` · ${tr("o'qildi")}`}</span>
            </div>
          ))}
        </div>
        {thread && !thread.open ? (
          <p className="muted small">{tr('Bu qabul bo\'yicha yozishma yopilgan.')}</p>
        ) : (
          <form className="chat-form" onSubmit={send}>
            <textarea rows={2} maxLength={1000} value={text} onChange={(e) => setText(e.target.value)}
              onKeyDown={(e) => { if (e.key === 'Enter' && (e.ctrlKey || e.metaKey) && !busy) send(e) }}
              placeholder={tr('Xabaringizni yozing')} aria-label={tr('Xabaringizni yozing')} />
            <button type="submit" className="btn btn-primary" disabled={busy || !text.trim()}>{tr('Yuborish')}</button>
          </form>
        )}
      </div>
    </Modal>
  )
}
