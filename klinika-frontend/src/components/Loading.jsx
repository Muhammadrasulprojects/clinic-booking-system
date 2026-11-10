export default function Loading({ text = 'Yuklanmoqda' }) {
  return (
    <div className="loading" role="status">
      <span className="loading-dot" aria-hidden="true" />
      {text}
    </div>
  )
}
