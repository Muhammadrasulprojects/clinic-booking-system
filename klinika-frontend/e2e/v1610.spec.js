import { test, expect } from './support.js'

const today = () => {
  const d = new Date()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

test('ro\'yxatdan o\'tish doim ochiq (email sozlanmagan bo\'lsa ham)', async ({ page, api }) => {
  api.on('GET /api/auth/recovery', { email: false, telegram: false, registration: true })
  await page.goto('/register')
  await expect(page.getByText('vaqtincha yopiq')).toHaveCount(0)
  await expect(page.getByRole('button', { name: 'Akkaunt yaratish' })).toBeEnabled()
})

test('kod yuborib bo\'lmasa, akkaunt faollashgani aytiladi', async ({ page, api }) => {
  api.on('POST /api/auth/verify-email/resend', { activated: true })
  await page.goto('/verify-email?email=ali%40mail.uz&resend=1')
  await expect(page.getByRole('heading', { name: 'Akkaunt faollashtirildi' })).toBeVisible()
  await expect(page.getByRole('link', { name: 'Kirish' }).last()).toHaveAttribute('href', '/login')
})

test.describe('bemor', () => {
  test.use({ role: 'PATIENT' })

  test('dorini "ichdim" deb belgilash saqlanadi', async ({ page, api }) => {
    const d = today()
    api.on('GET /api/appointments/medications', [{ id: 5, drugName: 'Paratsetamol', dosage: '500 mg', times: ['08:00', '20:00'],
      startDate: d, endDate: d, enabled: true, personName: 'Ali', active: true, takenToday: [], takenTotal: 0, dueTotal: 1 }])
    api.on('PUT /api/appointments/medications/5/intakes', (req) => {
      const body = req.postDataJSON()
      expect(body).toEqual({ date: d, time: '08:00', taken: true })
      return { id: 5, drugName: 'Paratsetamol', dosage: '500 mg', times: ['08:00', '20:00'], startDate: d, endDate: d,
        enabled: true, personName: 'Ali', active: true, takenToday: ['08:00'], takenTotal: 1, dueTotal: 1 }
    })
    await page.goto('/my/medications')
    await page.getByRole('button', { name: '08:00' }).click()
    await expect(page.getByRole('button', { name: '✓ 08:00' })).toHaveAttribute('aria-pressed', 'true')
    await expect(page.getByText('Ichilgan: 1 / 1 doza')).toBeVisible()
    expect(api.called('PUT /api/appointments/medications/5/intakes')).toBe(true)
  })

  test('ma\'lumotnomalar: QR-kod, PDF va tekshiruv havolasi', async ({ page }) => {
    await page.goto('/my/certificates')
    const first = page.locator('.cert').first()
    await expect(first.locator('.cert-qr img')).toHaveAttribute('src', /^data:image\/svg\+xml/)
    await expect(first.getByRole('button', { name: 'PDF yuklab olish' })).toBeVisible()
    await first.getByRole('button', { name: 'Batafsil' }).click()
    await expect(page.getByRole('dialog').getByRole('link', { name: 'Tekshirish sahifasi' })).toHaveAttribute('href', '/verify/tok0')
  })

  test('qurilmalarni tanlab chiqarish', async ({ page, api }) => {
    api.on('GET /api/auth/sessions', [
      { id: 1, device: 'Chrome · Windows', ip: '10.0.0.1', createdAt: '2026-12-10T10:00:00', lastUsedAt: '2026-12-15T10:00:00', current: true },
      { id: 2, device: 'Safari · iPhone', ip: '10.0.0.2', createdAt: '2026-12-11T10:00:00', lastUsedAt: '2026-12-14T10:00:00', current: false },
      { id: 3, device: 'Firefox · Linux', ip: '10.0.0.3', createdAt: '2026-12-12T10:00:00', lastUsedAt: '2026-12-13T10:00:00', current: false },
    ])
    api.on('DELETE /api/auth/sessions/2', null, 204)
    api.on('DELETE /api/auth/sessions/3', null, 204)
    await page.goto('/profile')
    await page.getByLabel('Safari · iPhone ni tanlash').check()
    await page.getByRole('button', { name: 'Tanlanganlardan chiqish (1)' }).click()
    await page.getByRole('dialog').getByRole('button', { name: 'Chiqish' }).click()
    await expect(page.getByText('Safari · iPhone: qurilma chiqarildi')).toBeVisible()
    expect(api.called('DELETE /api/auth/sessions/2')).toBe(true)
    expect(api.called('DELETE /api/auth/sessions/3')).toBe(false)
    await expect(page.getByRole('button', { name: 'Shu qurilmadan chiqish' })).toBeVisible()
    await expect(page.getByRole('button', { name: 'Boshqa barcha qurilmalardan chiqish' })).toBeVisible()
  })
})
