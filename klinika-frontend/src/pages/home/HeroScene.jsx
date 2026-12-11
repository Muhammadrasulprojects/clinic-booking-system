import { useEffect, useRef } from 'react'

/** WebGL bormi (eski brauzer yoki o'chirilgan grafika bo'lsa, sahna o'rniga CSS fon qoladi). */
function webglAvailable() {
  try {
    const c = document.createElement('canvas')
    return Boolean(window.WebGLRenderingContext && (c.getContext('webgl2') || c.getContext('webgl')))
  } catch {
    return false
  }
}

/**
 * 3D zarralar sahnasi uchun kanvas. Three.js faqat shu yerda, kerak bo'lganda yuklanadi (alohida fayl),
 * shuning uchun boshqa sahifalar tezligiga ta'sir qilmaydi. controlRef.current.next() — keyingi shakl.
 */
export default function HeroScene({ controlRef, onShape }) {
  const canvasRef = useRef(null)
  const onShapeRef = useRef(onShape)

  useEffect(() => {
    onShapeRef.current = onShape
  }, [onShape])

  useEffect(() => {
    const canvas = canvasRef.current
    if (!canvas || !webglAvailable()) return undefined
    let scene = null
    let cancelled = false
    const reduced = window.matchMedia?.('(prefers-reduced-motion: reduce)').matches ?? false
    import('./particleScene.js')
      .then(({ createParticleScene }) => {
        if (cancelled) return
        scene = createParticleScene(canvas, { reduced, onShape: (i) => onShapeRef.current?.(i) })
        if (controlRef) controlRef.current = scene
        canvas.classList.add('is-ready')
      })
      .catch(() => { /* sahna yuklanmasa, CSS fon qoladi */ })
    return () => {
      cancelled = true
      scene?.destroy()
      if (controlRef) controlRef.current = null
    }
  }, [controlRef])

  return <canvas ref={canvasRef} className="hero3d-canvas" aria-hidden="true" />
}
