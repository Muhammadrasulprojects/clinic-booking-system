/** Bahoni yulduzchalar bilan ko'rsatish. value: 0..5 (kasr bo'lishi mumkin, yaxlitlanadi). */
export default function Stars({ value, size = 'md' }) {
  const full = Math.round(value)
  return (
    <span className={`stars stars-${size}`} role="img" aria-label={`5 dan ${value}`}>
      {[1, 2, 3, 4, 5].map((i) => (
        <span key={i} className={i <= full ? 'star is-on' : 'star'} aria-hidden="true">
          ★
        </span>
      ))}
    </span>
  )
}

/** Shifokor kartochkasi va profili uchun: "★ 4.8 (12 ta baho)" yoki "Hali baho yo'q". */
export function RatingLine({ average, count }) {
  if (!count) return <span className="rating-line muted">Hali baho yo'q</span>
  return (
    <span className="rating-line">
      <span className="star is-on" aria-hidden="true">★</span>
      <strong>{average.toFixed(1)}</strong>
      <span className="muted">({count} ta baho)</span>
    </span>
  )
}
