/** Backenddagi PageResponse bilan ishlaydi: { page, totalPages }. page 0 dan boshlanadi. */
export default function Pagination({ page, totalPages, onChange }) {
  if (!totalPages || totalPages <= 1) return null
  return (
    <nav className="pagination" aria-label="Sahifalar">
      <button type="button" className="btn btn-ghost" disabled={page === 0} onClick={() => onChange(page - 1)}>
        Oldingi
      </button>
      <span className="pagination-info">
        {page + 1} / {totalPages}
      </span>
      <button
        type="button"
        className="btn btn-ghost"
        disabled={page + 1 >= totalPages}
        onClick={() => onChange(page + 1)}
      >
        Keyingi
      </button>
    </nav>
  )
}
