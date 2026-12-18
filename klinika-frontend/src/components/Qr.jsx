import { useEffect, useState } from 'react'

/** QR-kod SVG ko'rinishida (kutubxona kerak bo'lgandagina yuklanadi). */
export default function Qr({ value, label, className = 'cert-qr' }) {
  const [svg, setSvg] = useState(null)
  useEffect(() => {
    let live = true
    import('qrcode')
      .then((m) => (m.default ?? m).toString(value, { type: 'svg', margin: 1, errorCorrectionLevel: 'M', color: { dark: '#14302b', light: '#ffffff' } }))
      .then((s) => live && setSvg(s))
      .catch(() => {})
    return () => {
      live = false
    }
  }, [value])
  return (
    <div className={className} role="img" aria-label={label}>
      {svg ? <img src={`data:image/svg+xml;utf8,${encodeURIComponent(svg)}`} alt="" /> : null}
    </div>
  )
}
