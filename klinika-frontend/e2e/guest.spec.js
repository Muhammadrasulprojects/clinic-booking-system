import { test, expect } from './support.js'

test('bosh sahifa ochiladi va til almashadi', async ({ page, api }) => {
  await page.goto('/')
  await expect(page.getByRole('heading', { level: 1 })).toHaveText(/Shifokor qabuliga/)
  await page.getByRole('button', { name: 'Ру' }).or(page.locator('button[lang=ru]')).first().click()
  await expect(page.getByRole('heading', { level: 1 })).toHaveText(/Запишитесь/)
  expect(api.calls.length).toBeGreaterThan(0)
})

test('ro\'yxatdan o\'tish: emailga kelgan kod bilan yakunlanadi', async ({ page, api }) => {
  api.on('GET /api/auth/recovery', { email: true, telegram: false, registration: true })
  api.on('POST /api/auth/register', { token: null, user: null, twoFactorRequired: false, challenge: null, verifyEmail: 'ali@mail.uz' })
  api.on('POST /api/auth/verify-email', (req) => {
    const { code } = req.postDataJSON()
    return code === '123456'
      ? { token: 'h.e30.s', user: { id: 50, fullName: 'Ali Valiyev', role: 'PATIENT', permissions: [], email: 'ali@mail.uz', lang: 'uz' } }
      : { message: 'Kod noto\'g\'ri' }
  })
  await page.goto('/register')
  await page.getByLabel('Ism va familiya').fill('Ali Valiyev')
  await page.getByLabel('Email').fill('ali@mail.uz')
  await page.getByLabel('Telefon').fill('90 123 45 67')
  await page.getByLabel('Parol', { exact: true }).fill('Yaxshi-Parol-2026')
  await page.getByRole('button', { name: 'Akkaunt yaratish' }).click()

  await expect(page).toHaveURL(/\/verify-email\?email=ali%40mail\.uz/)
  await expect(page.getByText('ali@mail.uz manziliga 6 xonali kod')).toBeVisible()
  await page.getByLabel('Kod').fill('123456') // 6 ta raqam yozilishi bilan o'zi yuboriladi
  await expect(page).toHaveURL(/\/doctors/)
})

test('ro\'yxatdan o\'tish yopiq bo\'lsa, telefon ko\'rsatiladi', async ({ page, api }) => {
  api.on('GET /api/auth/recovery', { email: false, telegram: false, registration: false })
  await page.goto('/register')
  await expect(page.getByText("Onlayn ro'yxatdan o'tish vaqtincha yopiq")).toBeVisible()
  await expect(page.getByRole('button', { name: 'Akkaunt yaratish' })).toBeDisabled()
})

test('kirish: email tasdiqlanmagan bo\'lsa, kod sahifasi ochiladi', async ({ page, api }) => {
  api.on('POST /api/auth/login', { status: 403, error: 'EMAIL_NOT_VERIFIED', message: 'Emailingiz hali tasdiqlanmagan' }, 403)
  api.on('POST /api/auth/verify-email/resend', null, 204)
  await page.goto('/login')
  await page.getByLabel('Email').fill('ali@mail.uz')
  await page.getByLabel('Parol', { exact: true }).fill('Yaxshi-Parol-2026')
  await page.getByRole('button', { name: 'Kirish', exact: true }).click()
  await expect(page).toHaveURL(/\/verify-email/)
  // 16.9: yangi kodni kod sahifasining o'zi so'raydi va natijani aytadi
  await expect(page.getByText('ali@mail.uz manziliga yangi kod yubordik')).toBeVisible()
  expect(api.called('POST /api/auth/verify-email/resend')).toBe(true)
})

test('parolni tiklash: eskirgan havola darhol aytiladi', async ({ page, api }) => {
  api.on('GET /api/auth/reset-password/eski', { valid: false })
  await page.goto('/reset-password/eski')
  await expect(page.getByText('Havola eskirgan yoki allaqachon ishlatilgan')).toBeVisible()
  await expect(page.getByRole('link', { name: "Yangi havola so'rash" })).toBeVisible()
})

test('bosh sahifa: 3D sahna yuklanadi va "Keyingi shakl" shaklni almashtiradi', async ({ page }) => {
  await page.goto('/')
  const fact = page.locator('.hero3d-fact')
  await expect(fact).toContainText('Klinika belgisi')
  const canvas = page.locator('canvas.hero3d-canvas')
  await expect(canvas).toHaveCount(1)
  // WebGL bo'lmagan muhitda sahna yuklanmaydi, sahifa esa baribir ishlaydi (CSS fon)
  if (await canvas.evaluate((c) => c.classList.contains('is-ready')).catch(() => false)) {
    await page.getByRole('button', { name: /Keyingi shakl/ }).click()
    await expect(fact).toContainText('Yurak')
  }
  await expect(page.locator('.home-stat').first()).toContainText('+')
})
