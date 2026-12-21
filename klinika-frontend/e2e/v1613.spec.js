import { test, expect } from './support.js'

// 16.13: ro'yxatdan o'tish qat'iy — ism-familiya va to'g'ri O'zbekiston telefoni majburiy
test.describe('qat\'iy ro\'yxatdan o\'tish', () => {
  test.beforeEach(({ api }) => {
    api.on('GET /api/auth/recovery', { email: true, telegram: false, registration: true })
  })

  test('telefon yozish davomida +998 bilan guruhlanadi, harf kirmaydi', async ({ page }) => {
    await page.goto('/register')
    const phone = page.getByLabel('Telefon')
    await phone.click()
    await expect(phone).toHaveValue('+998 ')
    await phone.pressSequentially('90abc1234567')
    await expect(phone).toHaveValue('+998 90 123 45 67')
  })

  test('noto\'g\'ri telefon va to\'liq bo\'lmagan ism: so\'rov ketmaydi, xato maydon ostida', async ({ page, api }) => {
    await page.goto('/register')
    await page.getByLabel('Ism va familiya').fill('Ali')
    await page.getByLabel('Email').fill('ali@mail.uz')
    await page.getByLabel('Telefon').fill('12 345 67 89')
    await page.getByLabel('Parol', { exact: true }).fill('Yaxshi-Parol-2026')
    await page.getByRole('button', { name: 'Akkaunt yaratish' }).click()
    await expect(page.locator('.field-invalid .field-error')).toHaveText([
      "Ism va familiyani to'liq yozing (faqat harflar)",
      "Telefon raqam noto'g'ri. Namuna: +998 90 123 45 67",
    ])
    expect(api.called('POST /api/auth/register')).toBe(false)
  })

  test('telefonsiz ro\'yxatdan o\'tib bo\'lmaydi', async ({ page, api }) => {
    await page.goto('/register')
    await page.getByLabel('Ism va familiya').fill('Ali Valiyev')
    await page.getByLabel('Email').fill('ali@mail.uz')
    await page.getByLabel('Parol', { exact: true }).fill('Yaxshi-Parol-2026')
    await page.getByRole('button', { name: 'Akkaunt yaratish' }).click()
    await expect(page.locator('.field-invalid .field-error')).toHaveText('Telefon kiritilmagan')
    expect(api.called('POST /api/auth/register')).toBe(false)
  })

  test('band raqam: server xabari telefon maydoni ostida', async ({ page, api }) => {
    const msg = "Bu telefon raqami bilan bemor allaqachon ro'yxatdan o'tgan"
    api.on('POST /api/auth/register', (req) => {
      expect(req.postDataJSON().phone).toBe('+998 90 123 45 67')
      return { status: 400, message: msg, fieldErrors: { phone: msg } }
    }, 400)
    await page.goto('/register')
    await page.getByLabel('Ism va familiya').fill('  Ali   Valiyev ')
    await page.getByLabel('Email').fill('ali@mail.uz')
    await page.getByLabel('Telefon').fill('901234567')
    await page.getByLabel('Parol', { exact: true }).fill('Yaxshi-Parol-2026')
    await page.getByRole('button', { name: 'Akkaunt yaratish' }).click()
    await expect(page.locator('.field-invalid .field-error')).toHaveText(msg)
  })
})

test.describe('bemor profili', () => {
  test.use({ role: 'PATIENT' })

  test('bemor telefonini o\'chirib saqlay olmaydi', async ({ page, api }) => {
    await page.goto('/profile')
    const phone = page.locator('#phone')
    await phone.fill('')
    await page.getByRole('button', { name: 'Saqlash' }).first().click()
    await expect(page.locator('.field-invalid .field-error')).toHaveText('Telefon kiritilmagan')
    expect(api.called('PUT /api/me')).toBe(false)
  })
})
