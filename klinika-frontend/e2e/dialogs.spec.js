import { test, expect } from './support.js'

test.describe('shifokor', () => {
  test.use({ role: 'DOCTOR' })

  // 16.8 xatosi: oynada faqat bitta harf yozilardi (Modal har renderda fokusni o'ziga tortib olardi)
  test('qabul oynasida shikoyat, tashxis va tavsiyani to\'liq yozish mumkin', async ({ page }) => {
    await page.goto('/doctor')
    await page.getByRole('button', { name: /Qabulni boshlash|Tibbiy karta|Kartani to'ldirish/ }).first().click()
    const dialog = page.getByRole('dialog')
    await expect(dialog).toBeVisible()
    const complaints = dialog.getByLabel('Shikoyatlar')
    await complaints.fill('')
    await complaints.pressSequentially("Bosh og'rig'i, 3 kundan beri", { delay: 15 })
    await expect(complaints).toHaveValue("Bosh og'rig'i, 3 kundan beri")
    await expect(complaints).toBeFocused()
    const rec = dialog.getByLabel('Tavsiyalar')
    await rec.fill('')
    await rec.pressSequentially('Tuzni kamaytiring', { delay: 15 })
    await expect(rec).toHaveValue('Tuzni kamaytiring')
  })
})

test.describe('registrator', () => {
  test.use({ role: 'RECEPTIONIST' })

  test('bemorni yozish oynasida qidiruvga uzun matn yoziladi', async ({ page }) => {
    await page.goto('/reception')
    await page.getByRole('button', { name: 'Bemorni yozish' }).click()
    const box = page.getByRole('dialog').getByRole('searchbox').or(page.getByRole('dialog').locator('input').first())
    await box.first().pressSequentially('Dilnoza Karimova', { delay: 15 })
    await expect(box.first()).toHaveValue('Dilnoza Karimova')
  })
})
