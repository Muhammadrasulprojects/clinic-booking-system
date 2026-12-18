import { useState } from 'react'
import { initials } from '../utils/format.js'

/**
 * Shifokor rasmi yoki ism bosh harflari. Rasm ochilmasa (havola eskirgan, fayl o'chgan), bosh harflar ko'rinadi:
 * sahifada "singan rasm" belgisi chiqmaydi.
 */
export default function Avatar({ name, src, size = 'md' }) {
  const [broken, setBroken] = useState(null)
  if (src && broken !== src) {
    return <img className={`avatar avatar-${size}`} src={src} alt="" loading="lazy" decoding="async" onError={() => setBroken(src)} />
  }
  return (
    <span className={`avatar avatar-${size}`} aria-hidden="true">
      {initials(name)}
    </span>
  )
}
