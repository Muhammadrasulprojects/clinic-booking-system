import { test, expect, userFor } from './support.js'

// Nusxa vaqtlari testning o'z vaqtiga nisbatan: "oxirgi nusxa" doim yangi bo'lsin (sana o'tsa test buzilmasin)
const localIso = (msAgo) => {
  const d = new Date(Date.now() - msAgo)
  return new Date(d.getTime() - d.getTimezoneOffset() * 60000).toISOString().slice(0, 19)
}
const RECENT = localIso(2 * 3600 * 1000)
const HEARTBEAT = localIso(60 * 1000)

const system = {
  backups: { available: true, requested: false, alive: true, heartbeatAt: HEARTBEAT, requestedAt: null, totalBytes: 10485760,
    last: { time: RECENT, ok: true, restoreCheck: 'ok', sizeBytes: 5242880, durationSeconds: 12, tables: 48, appointments: 1234 },
    files: [{ name: 'klinika_2026-12-17_023000.dump', kind: 'daily', sizeBytes: 5242880, createdAt: RECENT },
      { name: 'klinika_2026-12-01_023000.dump', kind: 'monthly', sizeBytes: 5000000, createdAt: '2026-12-01T02:30:00' }] },
  audit: { live: 1200, archived: 300, oldestLive: '2025-01-01T00:00:00', oldestArchived: '2023-01-01T00:00:00', retentionDays: 730 },
  compose: 'docker compose -f docker-compose.prod.yml',
  data: { counts: { patients: 1534, family: 210, staff: 14, appointments: 8211, records: 6012, payments: 7650, labFiles: 2310, labDeleted: 1, certificates: 340, audit: 1500 }, lastDownload: null },
}

test.describe('admin', () => {
  test.use({ role: 'ADMIN' })

  test('menyuda havolalar yo\'q, ichki sahifada "← Bosh sahifa" paneli', async ({ page, api }) => {
    api.on('GET /api/admin/system', system)
    api.on('GET /api/admin/system/deleted-files', [])
    await page.goto('/admin/system')
    await expect(page.locator('#main-nav .nav-link')).toHaveCount(0)
    const bar = page.getByRole('navigation', { name: "Sahifa yo'li" })
    await expect(bar.getByText('Tizim')).toBeVisible()
    await bar.getByRole('link', { name: 'Bosh sahifa' }).click()
    await expect(page).toHaveURL(/\/admin$/)
    await expect(page.getByRole('navigation', { name: "Sahifa yo'li" })).toHaveCount(0)
    // Bosh sahifada hamma bo'lim, shu jumladan yangi "Ma'lumotnomalar"
    await expect(page.getByRole('link', { name: /Ma'lumotnomalar/ })).toBeVisible()
  })

  test('ichki sahifada bo\'lim nomi havola bo\'ladi (bemor kartasi → Bemorlar)', async ({ page }) => {
    await page.goto('/patients/5')
    const bar = page.getByRole('navigation', { name: "Sahifa yo'li" })
    await expect(bar.getByRole('link', { name: 'Bemorlar' })).toHaveAttribute('href', '/patients')
  })

  test('tizim: uch qadam, to\'liq nusxa bitta tugmada, o\'chirilgan fayl qaytariladi', async ({ page, api }) => {
    api.on('GET /api/admin/system', system)
    api.on('GET /api/admin/system/backups/full.zip', { ok: true })
    api.on('GET /api/admin/system/deleted-files', [{ id: 5, title: 'Qon tahlili', fileName: 'qon.pdf', sizeBytes: 120000, patientName: 'Ali Valiyev',
      uploadedByName: 'Dr Karimov', createdAt: '2026-12-15T10:00:00', deletedAt: '2026-12-16T09:00:00', deletedByName: 'Dr Karimov' }])
    api.on('POST /api/admin/system/deleted-files/5/restore', null, 204)
    await page.goto('/admin/system')
    await expect(page.getByText(/Hammasi joyida: oxirgi nusxa/)).toBeVisible()
    await expect(page.getByText('Hali birorta marta yuklab olinmagan.')).toBeVisible()
    await expect(page.locator('.inventory')).toContainText('1 534')
    // "Arxivlash" tugmasi yo'q: jurnal butun tarixi bilan ko'rinadi
    await expect(page.getByRole('button', { name: 'Arxivlash' })).toHaveCount(0)

    await page.getByRole('button', { name: "To'liq nusxani yuklab olish (ZIP)" }).click()
    await expect(page.getByText(/To'liq nusxa yuklab olindi/)).toBeVisible()
    expect(api.called('GET /api/admin/system/backups/full.zip')).toBe(true)

    // Barcha nusxalar ro'yxati ochiladigan blokda: oylik nusxa belgisi bilan
    await page.getByText(/Barcha nusxalar \(2 ta/).click()
    await expect(page.locator('.badge', { hasText: 'oylik' })).toBeVisible()

    await page.getByRole('button', { name: 'Qaytarish', exact: true }).click()
    await expect(page.getByText(/fayl qaytarildi/)).toBeVisible()
    expect(api.called('POST /api/admin/system/deleted-files/5/restore')).toBe(true)
  })

  test('statistika: sayt tashriflari paneli', async ({ page, api }) => {
    api.on('GET /api/admin/visits', { days: 30, online: 3, todayVisitors: 48, todayViews: 131, yesterdayVisitors: 52, periodVisitors: 1210,
      periodViews: 3980, newVisitors: 870, returningVisitors: 340, viewsPerVisitor: 3.3,
      daily: [{ date: '2026-12-16', visitors: 40, views: 100 }, { date: '2026-12-17', visitors: 48, views: 131 }],
      pages: [{ label: '/doctors/:id', value: 300 }], devices: [{ label: 'mobile', value: 800 }],
      referrers: [{ label: 'google.com', value: 210 }], audience: [{ label: 'GUEST', value: 900 }] })
    await page.goto('/admin/stats')
    const panel = page.locator('.visits')
    await expect(panel.getByText('Hozir saytda: 3')).toBeVisible()
    await expect(panel.getByText('Shifokor sahifasi')).toBeVisible()
    await expect(panel.locator('.hbar-label', { hasText: 'Telefon' })).toBeVisible()
    await expect(panel.getByText('google.com')).toBeVisible()
  })
})

test.describe('registrator', () => {
  test.use({ role: 'RECEPTIONIST' })

  test('admin ombor ruxsatini olsa, "Ombor" darhol yo\'qoladi va sahifadan chiqariladi', async ({ page, api }) => {
    const without = userFor('RECEPTIONIST', { permissions: ['APPOINTMENTS', 'CASH', 'REFUNDS', 'CRM', 'REPORTS'] })
    api.on('GET /api/me', without)
    // Jonli oqim: admin ruxsatni o'zgartirgani haqidagi xabar (16.12)
    await page.route('**/api/live/stream', (route) => route.fulfill({
      status: 200, contentType: 'text/event-stream',
      body: 'event: ready\ndata: {}\n\nevent: account\ndata: {"userId":11}\n\n',
    }))
    await page.goto('/reception/stock')
    await expect(page).toHaveURL(/\/reception$/)
    await expect(page.locator('#main-nav').getByRole('link', { name: 'Ombor' })).toHaveCount(0)
    await expect(page.locator('#main-nav').getByRole('link', { name: 'Kassa' })).toBeVisible()
  })

  test('CRM: ertangi qabullar birinchi, ro\'yxatda qidiruv, bemor kartasiga havola', async ({ page, api }) => {
    api.on('GET /api/reception/crm/summary', { counts: { TOMORROW: 6, FOLLOWUP: 0, NOSHOW: 0, DEBT: 0, NEVER: 1, LAPSED: 0, BIRTHDAY: 0, NEW: 0 } })
    const rows = Array.from({ length: 6 }, (_, i) => ({ patientId: 30 + i, name: i === 0 ? 'Aliyev Vali' : `Bemor ${i}`, phone: `+998 90 000 00 0${i}`,
      telegram: i === 0, detail: `Ertaga qabul: 1${i}:00 · Karimov Anvar`, lastVisit: null, visits: 1, lastContactAt: null,
      lastContactOutcome: null, nextContactOn: null, done: false }))
    api.on('GET /api/reception/crm/segments/TOMORROW', rows)
    await page.goto('/reception/crm')
    await expect(page.getByRole('heading', { name: 'Ertangi qabullar' })).toBeVisible()
    await expect(page.locator('.crm-row')).toHaveCount(6)
    await page.getByLabel("Ro'yxatdan qidirish").fill('aliyev')
    await expect(page.locator('.crm-row')).toHaveCount(1)
    await expect(page.locator('.crm-row').getByRole('link', { name: 'Aliyev Vali' })).toHaveAttribute('href', '/patients/30')
    await expect(page.locator('.crm-row').getByRole('link', { name: '+998 90 000 00 00' })).toHaveAttribute('href', 'tel:+998900000000')
  })
})

test.describe('laborant', () => {
  test.use({ role: 'LABORANT' })

  test('bir nechta fayl: nomi buyurtmadan, buyurtma faqat oxirgisida yopiladi', async ({ page, api }) => {
    const order = { id: 41, kind: 'LAB', appointmentId: 3, appointmentAt: '2026-12-16T10:00:00', patientName: 'Ali Valiyev',
      doctorName: 'Karimov Anvar', title: 'Biokimyo', note: null, status: 'IN_PROGRESS', createdAt: '2026-12-16T09:00:00', patientId: 5 }
    api.on('GET /api/lab/orders', [order])
    const bodies = []
    api.on('POST /api/lab/orders/41/result', (req) => {
      bodies.push(req.postData() ?? '')
      return { ...order, status: 'IN_PROGRESS' }
    })
    await page.goto('/lab')
    await page.getByRole('button', { name: 'Fayl biriktirish' }).click()
    const dialog = page.getByRole('dialog')
    await expect(dialog.getByLabel('Tahlil nomi')).toHaveValue('Biokimyo')
    await dialog.getByLabel('Fayl (PDF, JPG yoki PNG, 10 MB gacha)').setInputFiles([
      { name: 'a.pdf', mimeType: 'application/pdf', buffer: Buffer.from('%PDF-1.4 a') },
      { name: 'b.pdf', mimeType: 'application/pdf', buffer: Buffer.from('%PDF-1.4 b') },
    ])
    await expect(dialog.locator('.upload-item')).toHaveCount(2)
    await dialog.getByRole('button', { name: '2 ta faylni yuklash' }).click()
    await expect(page.getByText('Ali Valiyev: natija yuklandi, bemorga xabar yuborildi')).toBeVisible()
    expect(bodies).toHaveLength(2)
    expect(bodies[0]).toContain('Biokimyo (1/2)')
    expect(bodies[0]).toMatch(/name="finish"\r\n\r\nfalse/)
    expect(bodies[1]).toMatch(/name="finish"\r\n\r\ntrue/)
  })
})

test('mehmon: sahifa ochilishi anonim sanaladi (POST /api/visits)', async ({ page, api }) => {
  const sent = []
  api.on('POST /api/visits', (req) => {
    sent.push(req.postDataJSON())
    return {}
  })
  await page.goto('/doctors')
  await expect.poll(() => sent.length, { timeout: 8000 }).toBeGreaterThan(0)
  expect(sent[0].path).toBe('/doctors')
  expect(sent[0].vid).toMatch(/^[A-Za-z0-9-]{8,64}$/)
})
