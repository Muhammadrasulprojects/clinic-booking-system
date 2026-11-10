import { Link } from 'react-router-dom'

export default function NotFoundPage() {
  return (
    <div className="container page narrow">
      <h1>Sahifa topilmadi</h1>
      <p className="muted">Manzil noto'g'ri yozilgan yoki sahifa olib tashlangan.</p>
      <Link to="/" className="btn btn-primary">
        Bosh sahifaga qaytish
      </Link>
    </div>
  )
}
