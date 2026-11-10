import { useState } from 'react'
import { useAuth } from '../auth/AuthContext.jsx'
import { profileApi } from '../api/endpoints.js'
import Field from '../components/Field.jsx'
import Alert from '../components/Alert.jsx'

export default function ProfilePage() {
  const { user, setUser } = useAuth()
  const [form, setForm] = useState({ fullName: user.fullName, phone: user.phone ?? '' })
  const [fieldErrors, setFieldErrors] = useState({})
  const [message, setMessage] = useState(null)
  const [busy, setBusy] = useState(false)

  const onChange = (e) => {
    setForm({ ...form, [e.target.name]: e.target.value })
    setMessage(null)
  }

  const onSubmit = async (e) => {
    e.preventDefault()
    setBusy(true)
    setFieldErrors({})
    try {
      const updated = await profileApi.update({ fullName: form.fullName, phone: form.phone || null })
      setUser(updated)
      setMessage({ tone: 'success', text: "O'zgarishlar saqlandi" })
    } catch (err) {
      setFieldErrors(err.fieldErrors ?? {})
      setMessage({ tone: 'error', text: err.message })
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="container page narrow">
      <h1>Profil</h1>
      <form className="panel stack" onSubmit={onSubmit} noValidate>
        <div className="field">
          <span className="field-label">Email</span>
          <p className="static-value">{user.email}</p>
        </div>
        <Field label="Ism va familiya" name="fullName" value={form.fullName} onChange={onChange} error={fieldErrors.fullName} />
        <Field label="Telefon" name="phone" type="tel" value={form.phone} onChange={onChange} error={fieldErrors.phone} />
        {message && <Alert tone={message.tone}>{message.text}</Alert>}
        <div>
          <button type="submit" className="btn btn-primary" disabled={busy}>
            {busy ? 'Saqlanmoqda' : 'Saqlash'}
          </button>
        </div>
      </form>
    </div>
  )
}
