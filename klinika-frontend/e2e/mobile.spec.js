import { test, expect } from './support.js'

test('telefonda menyu ochiladi va sahifa gorizontal siljimaydi', async ({ page }) => {
  await page.goto('/')
  await page.getByRole('button', { name: 'Menyu' }).click()
  await expect(page.locator('#main-nav')).toBeVisible()
  const overflow = await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth)
  expect(overflow).toBeLessThanOrEqual(1)
})

for (const [role, path] of [[null, '/doctors/3'], ['DOCTOR', '/doctor/schedule'], ['ADMIN', '/admin/stats'], ['RECEPTIONIST', '/reception/cash'],
  ['LABORANT', '/lab'], ['PATIENT', '/my/appointments'], ['ADMIN', '/admin/users']]) {
  test.describe(`telefon: ${role ?? 'mehmon'} ${path}`, () => {
    test.use({ role })
    test('gorizontal siljish yo\'q', async ({ page }) => {
      await page.goto(path)
      await page.waitForLoadState('networkidle')
      const overflow = await page.evaluate(() => document.documentElement.scrollWidth - document.documentElement.clientWidth)
      expect(overflow).toBeLessThanOrEqual(1)
    })
  })
}

test.describe('telefon: shifokor qabul oynasi', () => {
  test.use({ role: 'DOCTOR' })
  test('oyna ekranga sig\'adi va yoziladi', async ({ page }) => {
    await page.goto('/doctor')
    await page.getByRole('button', { name: /Qabulni boshlash|Tibbiy karta|Kartani to'ldirish/ }).first().click()
    const dialog = page.getByRole('dialog')
    const box = await dialog.boundingBox()
    const vw = page.viewportSize().width
    expect(box.x).toBeGreaterThanOrEqual(0)
    expect(box.x + box.width).toBeLessThanOrEqual(vw + 1)
    await dialog.getByLabel('Shikoyatlar').fill('')
    await dialog.getByLabel('Shikoyatlar').pressSequentially('Yo\'tal', { delay: 15 })
    await expect(dialog.getByLabel('Shikoyatlar')).toHaveValue(/Yo'tal$/)
  })
})
