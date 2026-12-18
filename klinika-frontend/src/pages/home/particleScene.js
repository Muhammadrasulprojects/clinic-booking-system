import {
  AdditiveBlending,
  BufferAttribute,
  BufferGeometry,
  Clock,
  Color,
  Group,
  PerspectiveCamera,
  Points,
  Scene,
  ShaderMaterial,
  Vector3,
  WebGLRenderer,
} from 'three'

/**
 * Bosh sahifadagi "tirik zarralar" sahnasi (16.7). Bir necha ming nuqta navbatma-navbat shakllarga yig'iladi:
 * klinika belgisi (xoch) → uradigan yurak → aylanayotgan DNK → "BaxaMed" yozuvi → hujayra.
 * Shakllar orasidagi o'tish GPU'da hisoblanadi (vertex shader): har nuqta o'z kechikishi bilan girdob bo'lib uchadi.
 * Sichqoncha zarralarni itaradi, bosilganda zarb to'lqini chiqib, keyingi shaklga o'tadi.
 *
 * Kutubxona faqat bosh sahifada yuklanadi (alohida chunk). prefers-reduced-motion yoqilgan bo'lsa,
 * sahna bitta kadr chizadi va harakatlanmaydi. Ko'rinmay qolganda (boshqa tab, pastga aylantirilgan) to'xtaydi.
 */

const PALETTE = { pine: new Color('#2fa58c'), mint: new Color('#bff3e3'), saffron: new Color('#f2b84b') }

// ---------------------------------------------------------------------------
// Shakllar: har biri n ta nuqta (x, y, z), taxminan [-2.2, 2.2] oralig'ida
// ---------------------------------------------------------------------------

const rand = (a = -1, b = 1) => a + Math.random() * (b - a)

function cross(n) {
  const out = new Float32Array(n * 3)
  for (let i = 0; i < n; i++) {
    // Ikki to'rtburchak (vertikal va gorizontal), qalinligi bilan; burchaklar biroz yumaloq
    const vertical = Math.random() < 0.5
    let x = rand(-0.55, 0.55)
    let y = rand(-1.75, 1.75)
    if (!vertical) [x, y] = [y, x]
    const z = rand(-0.35, 0.35)
    const edge = Math.random() < 0.55 // nuqtalarning ko'pi sirtda: shakl aniqroq ko'rinadi
    if (edge) {
      const s = Math.random()
      if (vertical) x = s < 0.5 ? Math.sign(x || 1) * 0.55 : x
      else y = s < 0.5 ? Math.sign(y || 1) * 0.55 : y
    }
    out.set([x, y, z], i * 3)
  }
  return out
}

function heart(n) {
  // Tekis yurak (x² + y² − 1)³ − x²·y³ ≤ 0, "puflangan" qalinlik bilan: o'rtasi qalin, chetlari yupqa.
  // Old tomondan aniq yurak ko'rinadi; sahna uni aylantirmaydi, faqat chayqaltiradi.
  const out = new Float32Array(n * 3)
  let i = 0
  let guard = 0
  while (i < n && guard++ < n * 60) {
    const x = rand(-1.25, 1.25)
    const y = rand(-1.1, 1.3)
    const g = (x * x + y * y - 1) ** 3 - x * x * y ** 3
    if (g > 0) continue
    const thick = 0.62 * Math.cbrt(-g)
    const onSurface = Math.random() < 0.75
    const z = (Math.random() < 0.5 ? -1 : 1) * thick * (onSurface ? 1 : Math.random())
    out.set([x * 1.55, y * 1.55 - 0.1, z * 1.55], i * 3)
    i++
  }
  return i < n ? cell(n) : out
}

function helix(n) {
  const out = new Float32Array(n * 3)
  const turns = 3.2
  for (let i = 0; i < n; i++) {
    const u = Math.random()
    const a = u * Math.PI * 2 * turns
    const y = (u - 0.5) * 4.4
    const r = 0.95
    if (Math.random() < 0.72) {
      // ikki ip
      const phase = Math.random() < 0.5 ? 0 : Math.PI
      out.set([Math.cos(a + phase) * r + rand(-0.06, 0.06), y + rand(-0.05, 0.05), Math.sin(a + phase) * r + rand(-0.06, 0.06)], i * 3)
    } else {
      // asos juftlari: iplar orasidagi "zinapoya"
      const rung = Math.round(u * turns * 10) / (turns * 10)
      const ra = rung * Math.PI * 2 * turns
      const s = rand(-1, 1)
      out.set([Math.cos(ra) * r * s, (rung - 0.5) * 4.4, Math.sin(ra) * r * s], i * 3)
    }
  }
  return out
}

function cell(n) {
  const out = new Float32Array(n * 3)
  for (let i = 0; i < n; i++) {
    const v = new Vector3(rand(), rand(), rand()).normalize()
    const nucleus = Math.random() < 0.28
    const wobble = 1 + 0.08 * Math.sin(v.x * 6) * Math.cos(v.y * 5)
    const r = nucleus ? 0.55 * Math.cbrt(Math.random()) : 1.75 * wobble
    out.set([v.x * r + (nucleus ? 0.35 : 0), v.y * r + (nucleus ? 0.2 : 0), v.z * r], i * 3)
  }
  return out
}

/** Matnni 2D kanvasga chizib, piksellardan nuqtalar olamiz. */
function word(n, text) {
  const out = new Float32Array(n * 3)
  const c = document.createElement('canvas')
  const W = 900
  const H = 260
  c.width = W
  c.height = H
  const g = c.getContext('2d', { willReadFrequently: true })
  g.fillStyle = '#fff'
  g.textAlign = 'center'
  g.textBaseline = 'middle'
  g.font = '800 170px "Plus Jakarta Sans", "Segoe UI", Arial, sans-serif'
  g.fillText(text, W / 2, H / 2)
  const data = g.getImageData(0, 0, W, H).data
  const pts = []
  for (let y = 0; y < H; y += 2) {
    for (let x = 0; x < W; x += 2) if (data[(y * W + x) * 4 + 3] > 128) pts.push([x, y])
  }
  if (pts.length === 0) return cell(n)
  const scale = 3.7 / W
  for (let i = 0; i < n; i++) {
    const [x, y] = pts[Math.floor(Math.random() * pts.length)]
    out.set([(x - W / 2) * scale + rand(-0.01, 0.01), -(y - H / 2) * scale + rand(-0.01, 0.01), rand(-0.12, 0.12)], i * 3)
  }
  return out
}

/** Boshlanish: nuqtalar katta sferada sochilgan ("portlash"dan yig'iladi). */
function scattered(n) {
  const out = new Float32Array(n * 3)
  for (let i = 0; i < n; i++) {
    const v = new Vector3(rand(), rand(), rand()).normalize().multiplyScalar(rand(4, 9))
    out.set([v.x, v.y, v.z], i * 3)
  }
  return out
}

// ---------------------------------------------------------------------------
// Shaderlar
// ---------------------------------------------------------------------------

const vertex = /* glsl */ `
  attribute vec3 aFrom;
  attribute vec3 aTo;
  attribute float aRand;
  uniform float uMorph;
  uniform float uTime;
  uniform float uBeat;
  uniform float uBurst;
  uniform float uSize;
  uniform float uPixelRatio;
  uniform vec3 uMouse;
  uniform float uMouseForce;
  varying float vRand;
  varying float vGlow;

  mat2 rot(float a) { float c = cos(a), s = sin(a); return mat2(c, -s, s, c); }

  void main() {
    // Har bir nuqta o'z vaqtida yo'lga chiqadi: o'tish "to'lqin" bo'lib ko'rinadi
    float m = smoothstep(0.0, 1.0, clamp((uMorph - aRand * 0.4) / 0.6, 0.0, 1.0));
    vec3 p = mix(aFrom, aTo, m);
    float flight = sin(m * 3.14159);
    p.xz = rot(flight * (1.2 + aRand * 2.4)) * p.xz;
    p += normalize(p + 0.0001) * flight * (0.35 + aRand * 0.9);

    // Nafas: har bir nuqta joyida sekin tebranadi
    p += 0.025 * vec3(sin(uTime * 1.3 + aRand * 40.0), cos(uTime * 1.1 + aRand * 31.0), sin(uTime * 0.9 + aRand * 17.0));
    p *= 1.0 + uBeat * 0.07;

    // Sichqoncha itaradi
    vec3 d = p - uMouse;
    float dist = length(d.xy);
    p += normalize(d + 0.0001) * uMouseForce * 0.55 / (1.0 + dist * dist * 7.0);

    // Bosilganda zarb to'lqini
    p += normalize(p + 0.0001) * uBurst * (0.6 + aRand * 1.6);

    vec4 mv = modelViewMatrix * vec4(p, 1.0);
    gl_Position = projectionMatrix * mv;
    gl_PointSize = uSize * uPixelRatio * (0.55 + aRand * 0.9) * (1.0 + uBeat * 0.25) / -mv.z;
    vRand = aRand;
    vGlow = flight + uBurst;
  }
`

const fragment = /* glsl */ `
  uniform vec3 uPine;
  uniform vec3 uMint;
  uniform vec3 uSaffron;
  varying float vRand;
  varying float vGlow;

  void main() {
    vec2 c = gl_PointCoord - 0.5;
    float r = length(c);
    if (r > 0.5) discard;
    // 16.10: tiniq disk (chetlari piksel aniqligida silliqlanadi) + kichik nur. Avval butun nuqta yumshoq
    // dog' edi va katta/4K ekranda "xira" ko'rinardi.
    float aa = max(fwidth(r), 0.0015);
    float disc = 1.0 - smoothstep(0.30 - aa, 0.30 + aa, r);
    float halo = pow(1.0 - r * 2.0, 3.0) * 0.32;
    vec3 col = mix(uPine, uMint, smoothstep(0.15, 0.85, vRand));
    col = mix(col, uSaffron, step(0.93, vRand) + vGlow * 0.35);
    col += disc * 0.18; // markazi biroz yorqinroq
    gl_FragColor = vec4(col, (disc * 0.85 + halo) * (0.75 + vGlow * 0.35));
  }
`

// ---------------------------------------------------------------------------
// Sahna
// ---------------------------------------------------------------------------

/**
 * @param {HTMLCanvasElement} canvas
 * @param {{ reduced?: boolean, onShape?: (index: number) => void }} opts
 * @returns {{ next: () => void, destroy: () => void, shapes: string[] }}
 */
export function createParticleScene(canvas, { reduced = false, onShape } = {}) {
  const small = window.innerWidth < 760
  // 16.12: kuchsiz qurilma (2-4 yadro yoki kam xotira) — zarralar kamroq, piksel zichligi 2x gacha: qotmaydi
  const lowPower = (navigator.hardwareConcurrency || 8) <= 4 || (navigator.deviceMemory || 8) <= 3
  // 16.10: katta (2K/4K) ekranda zarralar ko'proq — shakl siyrak va "xira" ko'rinmaydi
  const screenPx = window.screen ? window.screen.width * window.screen.height * (window.devicePixelRatio || 1) ** 2 : 0
  const N = small ? (lowPower ? 6500 : 9000) : screenPx > 5_000_000 ? (lowPower ? 14000 : 26000) : lowPower ? 12000 : 18000
  // Har bir shaklning nuqtalari bir xil tasodifiy tartibda: istalgan "boshi" butun shaklni bir tekis qoplaydi
  // (sekin qurilmada faqat bir qismi chizilsa ham shakl to'liq ko'rinadi)
  const order = new Uint32Array(N)
  for (let i = 0; i < N; i++) order[i] = i
  for (let i = N - 1; i > 0; i--) {
    const j = Math.floor(Math.random() * (i + 1))
    const swap = order[i]
    order[i] = order[j]
    order[j] = swap
  }
  const permute = (arr) => {
    const out = new Float32Array(arr.length)
    for (let i = 0; i < N; i++) {
      const k = order[i] * 3
      out[i * 3] = arr[k]
      out[i * 3 + 1] = arr[k + 1]
      out[i * 3 + 2] = arr[k + 2]
    }
    return out
  }
  const shapes = [cross(N), heart(N), helix(N), word(N, 'BaxaMed'), cell(N)].map(permute)
  const names = ['cross', 'heart', 'dna', 'word', 'cell']

  const renderer = new WebGLRenderer({ canvas, antialias: false, alpha: true, powerPreference: 'high-performance' })
  // 16.10: ekranning haqiqiy zichligida chiziladi (telefon 3x, Retina 2x, 4K), faqat juda katta kanvasda
  // piksellar soni ~4K bilan cheklanadi. Avval 1.75 bilan cheklangani uchun tasvir cho'zilib, xira ko'rinardi.
  const MAX_PIXELS = 3840 * 2160 * 1.15
  // 16.12: moslashuvchan sifat — kadrlar sekinlashsa (FPS < 45), avval zarralar, keyin piksel zichligi kamayadi
  let quality = 1
  const pixelRatioFor = (w, h) => {
    const want = Math.min(window.devicePixelRatio || 1, lowPower ? 2 : 3) * quality
    const area = Math.max(1, w * h)
    return Math.max(1, Math.min(want, Math.sqrt(MAX_PIXELS / area)))
  }
  let dpr = pixelRatioFor(canvas.clientWidth || window.innerWidth, canvas.clientHeight || window.innerHeight)
  renderer.setPixelRatio(dpr)

  const scene = new Scene()
  const camera = new PerspectiveCamera(45, 1, 0.1, 100)
  camera.position.set(0, 0, 7.2)

  const geometry = new BufferGeometry()
  const from = reduced ? shapes[0].slice() : scattered(N)
  const to = shapes[0].slice()
  const randoms = new Float32Array(N)
  for (let i = 0; i < N; i++) randoms[i] = Math.random()
  geometry.setAttribute('position', new BufferAttribute(to.slice(), 3)) // chegaralar uchun; shader aFrom/aTo'ni ishlatadi
  geometry.setAttribute('aFrom', new BufferAttribute(from, 3))
  geometry.setAttribute('aTo', new BufferAttribute(to, 3))
  geometry.setAttribute('aRand', new BufferAttribute(randoms, 1))

  const uniforms = {
    uMorph: { value: reduced ? 1 : 0 },
    uTime: { value: 0 },
    uBeat: { value: 0 },
    uBurst: { value: 0 },
    uSize: { value: small ? 30 : 27 },
    uPixelRatio: { value: dpr },
    uMouse: { value: new Vector3(99, 99, 0) },
    uMouseForce: { value: 0 },
    uPine: { value: PALETTE.pine },
    uMint: { value: PALETTE.mint },
    uSaffron: { value: PALETTE.saffron },
  }
  const material = new ShaderMaterial({
    vertexShader: vertex,
    fragmentShader: fragment,
    uniforms,
    transparent: true,
    depthWrite: false,
    blending: AdditiveBlending,
  })
  const points = new Points(geometry, material)
  points.frustumCulled = false
  const group = new Group()
  group.add(points)
  scene.add(group)

  // Holat
  let current = 0
  let morphStart = 0
  let morphing = !reduced
  const MORPH = 2.4 // soniya
  const HOLD = 3.6
  let nextAt = MORPH + HOLD
  const clock = new Clock()
  const pointer = { x: 0, y: 0, active: false }
  let burst = 0
  let raf = 0
  let visible = true
  let lastT = 0

  function resize() {
    const w = canvas.clientWidth
    const h = canvas.clientHeight
    if (!w || !h) return
    dpr = pixelRatioFor(w, h) // boshqa monitorga o'tkazilsa yoki masshtab o'zgarsa
    renderer.setPixelRatio(dpr)
    uniforms.uPixelRatio.value = dpr
    renderer.setSize(w, h, false)
    camera.aspect = w / h
    camera.updateProjectionMatrix()
    // Keng ekranda shakl o'ngda, matn chapda; telefonda o'rtada
    // Telefonda shakl tepada turadi, matn pastda: bir-birini to'smaydi
    const vh = 2 * Math.tan((camera.fov * Math.PI) / 360) * camera.position.z
    group.position.x = w > 900 ? 1.75 : 0
    group.position.y = w > 900 ? 0 : vh * 0.255
    // 16.10: telefonda shakl kichikroq: sarlavha (logotip) va matnga tegmaydi
    group.scale.setScalar(w > 900 ? 1 : Math.min(0.56, w / 700))
    if (reduced) renderer.render(scene, camera)
  }

  function goTo(index, now) {
    const geo = geometry
    const fromAttr = geo.getAttribute('aFrom')
    const toAttr = geo.getAttribute('aTo')
    fromAttr.array.set(toAttr.array) // hozirgi shakl → boshlanish nuqtasi
    toAttr.array.set(shapes[index])
    fromAttr.needsUpdate = true
    toAttr.needsUpdate = true
    current = index
    morphStart = now
    morphing = true
    uniforms.uMorph.value = 0
    nextAt = now + MORPH + HOLD
    onShape?.(index)
  }

  function next() {
    if (reduced) return
    burst = 1
    goTo((current + 1) % shapes.length, clock.getElapsedTime())
  }

  // FPS kuzatuvchisi: har 2 soniyada o'rtacha tezlik; sekin bo'lsa sifat bir pog'ona pasayadi (ko'pi bilan 4 marta)
  let frames = 0
  let windowStart = 0
  let steps = 0
  let drawCount = N
  function govern(now) {
    frames++
    if (!windowStart) windowStart = now
    const span = now - windowStart
    if (span < 2) return
    const fps = frames / span
    frames = 0
    windowStart = now
    if (fps >= 45 || steps >= 4 || morphStart > now - 0.5) return
    steps++
    if (drawCount > N * 0.55) {
      drawCount = Math.floor(drawCount * 0.78)
      geometry.setDrawRange(0, drawCount)
    } else if (quality > 0.6) {
      quality = Math.max(0.6, quality * 0.8)
      resize()
    }
  }

  function frame() {
    if (!visible) {
      raf = 0 // ko'rinmayapti (boshqa tab yoki pastga aylantirilgan): sikl to'xtaydi, batareya tejaladi
      return
    }
    raf = requestAnimationFrame(frame)
    const now = clock.getElapsedTime()
    govern(now)
    uniforms.uTime.value = now

    if (morphing) {
      const k = Math.min(1, (now - morphStart) / MORPH)
      uniforms.uMorph.value = k
      if (k >= 1) morphing = false
    } else if (now >= nextAt) {
      goTo((current + 1) % shapes.length, now)
    }

    // Yurak urishi: ikki zarb (lub-dub), yurak shaklida kuchli
    const beatPhase = (now * 1.15) % 1
    const beat = Math.exp(-((beatPhase - 0.08) ** 2) / 0.002) + 0.6 * Math.exp(-((beatPhase - 0.26) ** 2) / 0.002)
    uniforms.uBeat.value = beat * (names[current] === 'heart' ? 1 : 0.25)

    burst *= 0.92
    uniforms.uBurst.value = burst

    // Sichqoncha: dunyo koordinatasiga (z=0 tekislik), guruh siljishini hisobga olib
    const target = pointer.active ? 1 : 0
    uniforms.uMouseForce.value += (target - uniforms.uMouseForce.value) * 0.08
    const vh = 2 * Math.tan((camera.fov * Math.PI) / 360) * camera.position.z
    const mx = pointer.x * vh * camera.aspect * 0.5 - group.position.x
    const my = pointer.y * vh * 0.5 - group.position.y
    uniforms.uMouse.value.set(mx / group.scale.x, my / group.scale.y, 0)

    // Sekin aylanish va sichqonchaga ergashuvchi og'ish
    const dt = Math.min(0.05, now - lastT)
    lastT = now
    if (names[current] === 'word' || names[current] === 'heart') {
      // Yozuv o'qilishi uchun old tomonga buriladi (eng yaqin burchak orqali)
      const r = points.rotation.y % (Math.PI * 2)
      const wrapped = r > Math.PI ? r - Math.PI * 2 : r < -Math.PI ? r + Math.PI * 2 : r
      const sway = names[current] === 'heart' ? Math.sin(now * 0.9) * 0.45 : 0
      points.rotation.y = wrapped + (sway - wrapped) * 0.06
    } else {
      points.rotation.y += (names[current] === 'dna' ? 0.6 : 0.22) * dt
    }
    group.rotation.x += ((pointer.active ? -pointer.y * 0.25 : 0) - group.rotation.x) * 0.05
    group.rotation.y += ((pointer.active ? pointer.x * 0.35 : 0) - group.rotation.y) * 0.05

    renderer.render(scene, camera)
  }

  const onMove = (e) => {
    const r = canvas.getBoundingClientRect()
    pointer.x = ((e.clientX - r.left) / r.width) * 2 - 1
    pointer.y = -(((e.clientY - r.top) / r.height) * 2 - 1)
    pointer.active = true
  }
  const onLeave = () => {
    pointer.active = false
  }
  const wake = () => {
    if (visible && !raf && !reduced && !destroyed) {
      lastT = clock.getElapsedTime()
      windowStart = 0
      frames = 0
      raf = requestAnimationFrame(frame)
    }
  }
  const onVisibility = () => {
    visible = !document.hidden && inView
    wake()
  }
  let inView = true
  let destroyed = false
  const io = new IntersectionObserver(([entry]) => {
    inView = entry.isIntersecting
    visible = !document.hidden && inView
    wake()
  })
  io.observe(canvas)

  const ro = new ResizeObserver(resize)
  ro.observe(canvas)
  window.addEventListener('resize', resize) // brauzer masshtabi (Ctrl +/-) piksel zichligini o'zgartiradi
  resize()

  if (reduced) {
    renderer.render(scene, camera)
  } else {
    window.addEventListener('pointermove', onMove, { passive: true })
    document.addEventListener('pointerleave', onLeave)
    document.addEventListener('visibilitychange', onVisibility)
    morphStart = 0.15
    frame()
  }

  return {
    shapes: names,
    next,
    destroy() {
      destroyed = true
      cancelAnimationFrame(raf)
      io.disconnect()
      ro.disconnect()
      window.removeEventListener('resize', resize)
      window.removeEventListener('pointermove', onMove)
      document.removeEventListener('pointerleave', onLeave)
      document.removeEventListener('visibilitychange', onVisibility)
      geometry.dispose()
      material.dispose()
      renderer.dispose()
    },
  }
}
