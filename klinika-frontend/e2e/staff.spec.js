import { test, expect } from './support.js'

test.describe('registrator', () => {
  test.use({ role: 'RECEPTIONIST' })

  test('bemor keldi deb belgilanadi, kam ishlatiladigan amallar ••• menyusida', async ({ page, api }) => {
    await page.goto('/reception')
    await expect(page.getByRole('heading', { name: 'Registratura' })).toBeVisible()
    const row = page.locator('.appt').first()
    await row.getByRole('button', { name: 'Keldi' }).click()
    await expect.poll(() => api.calls.some((c) => /^PATCH \/api\/reception\/appointments\/\d+\/check-in/.test(c))).toBe(true)
    await row.getByRole('button', { name: 'Boshqa amallar' }).click()
    await expect(page.getByRole('menuitem', { name: 'Qabulni bekor qilish' })).toBeVisible()
    await page.keyboard.press('Escape')
    await expect(page.getByRole('menu')).toHaveCount(0)
  })
})

test.describe('kassir', () => {
  test.use({ role: 'CASHIER' })

  test('kassaga tushadi, qabulga yozish va tibbiy karta yo\'q', async ({ page }) => {
    await page.goto('/')
    await page.goto('/login')
    await expect(page).toHaveURL(/\/reception\/cash|\/login/)
    await page.goto('/reception')
    await expect(page.getByRole('button', { name: 'Bemorni yozish' })).toHaveCount(0)
    await expect(page.locator('.patient-link')).toHaveCount(0)
    const nav = page.locator('#main-nav')
    await expect(nav.getByRole('link', { name: 'Kassa' })).toBeVisible()
    await page.goto('/patients')
    await expect(page).not.toHaveURL(/\/patients/)
  })
})

test.describe('omborchi', () => {
  test.use({ role: 'WAREHOUSE' })

  test('faqat ombor bilan ishlaydi', async ({ page }) => {
    await page.goto('/reception')
    await expect(page).toHaveURL(/\/reception\/stock/)
    await expect(page.locator('#main-nav').getByRole('link', { name: 'Ombor', exact: true })).toBeVisible()
  })
})

test.describe('laborant', () => {
  test.use({ role: 'LABORANT' })

  test('qidiruv navbatni bemor bo\'yicha saralaydi', async ({ page }) => {
    await page.goto('/lab')
    const rows = page.locator('.appt')
    await expect(rows.first()).toBeVisible()
    expect(await rows.count()).toBeGreaterThan(1)
    const name = (await rows.first().locator('.appt-title').innerText()).trim()
    await page.getByPlaceholder('Bemor, tahlil yoki raqam').fill(name.split(' ')[0])
    await expect(rows).not.toHaveCount(0)
    await page.getByPlaceholder('Bemor, tahlil yoki raqam').fill('mavjud-emas-xyz')
    await expect(page.getByText('Hech narsa topilmadi')).toBeVisible()
  })
})

test.describe('admin', () => {
  test.use({ role: 'ADMIN' })

  test('bosh sahifadan istalgan bo\'limga, jumladan laboratoriyaga o\'tadi', async ({ page }) => {
    await page.goto('/admin')
    await expect(page.getByRole('heading', { level: 1 })).toHaveText(/Xush kelibsiz/)
    await page.locator('.tile', { hasText: 'Laboratoriya' }).click()
    await expect(page).toHaveURL(/\/lab$/)
    await expect(page.getByRole('heading', { name: 'Tahlillar' })).toBeVisible()
  })

  test('xatolar jurnali: tuzatildi deb belgilanadi', async ({ page, api }) => {
    api.on('GET /api/admin/errors', [{ id: 7, source: 'CLIENT', message: 'TypeError: x is undefined', detail: 'at App', path: '/reception',
      userAgent: 'Chrome', appVersion: '16.6', occurrences: 3, firstSeen: '2026-12-08T10:00:00', lastSeen: '2026-12-09T09:00:00',
      resolved: false, userName: 'Madina Rasulova' }])
    api.on('GET /api/admin/system', {
      backups: { available: true, requested: false, files: [], totalBytes: 0,
        last: { time: '2026-12-09T02:30:04', ok: true, sizeBytes: 1712345, restoreCheck: 'ok', tables: 46, appointments: 120, durationSeconds: 3 } },
      audit: { live: 150, archived: 0, oldestLive: '2026-01-01T10:00:00', oldestArchived: null, retentionDays: 730 },
    })
    api.on('POST /api/admin/errors/7/resolve', null, 204)
    await page.goto('/admin/system')
    await expect(page.getByText('TypeError: x is undefined')).toBeVisible()
    await page.getByRole('button', { name: 'Tuzatildi' }).click()
    await expect.poll(() => api.called('POST /api/admin/errors/7/resolve')).toBe(true)
  })
})
