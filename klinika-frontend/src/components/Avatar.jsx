import { initials } from '../utils/format.js'

export default function Avatar({ name, src, size = 'md' }) {
  if (src) return <img className={`avatar avatar-${size}`} src={src} alt="" />
  return (
    <span className={`avatar avatar-${size}`} aria-hidden="true">
      {initials(name)}
    </span>
  )
}
