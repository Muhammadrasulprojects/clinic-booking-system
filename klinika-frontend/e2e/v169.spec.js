import { readFileSync } from 'node:fs'
import { test, expect } from './support.js'

const samples = JSON.parse(readFileSync(new URL('./fixtures/api-samples.json', import.meta.url), 'utf8'))

// 1x1 PNG: brauzer uni ochib, kvadrat JPEG qilib yuboradi
const PNG = Buffer.from('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNkYAAAAAYAAjCB0C8AAAAASUVORK5CYII=', 'base64')

const MAIL_OFF = {
  source: 'env', enabled: false, host: '', port: 587, security: 'STARTTLS', username: '', passwordSet: false,
  fromName: 'BaxaMed klinikasi', fromAddress: 'no-reply@baxamed.uz', ready: false, lastSuccessAt: null, lastFailure: null,
}

async function fillRegister(page) {
  await page.getByLabel('Ism va familiya').fill('Ali Valiyev')
  await page.getByLabel('Email').fill('ali@mail.uz')
  await page.getByLabel('Telefon').fill('90 123 45 67')
  await page.getByLabel('Parol', { exact: true }).fill('Yaxshi-Parol-2026')
  await page.getByRole('button', { name: 'Akkaunt yaratish' }).click()
}

test.describe('ro\'yxatdan o\'tish: xatolar tushunarli', () => {
  test.beforeEach(({ api }) => {
    api.on('GET /api/auth/recovery', { email: true, telegram: false, registration: true })
  })

  test('band email: maydon ostida xabar va kirish / parolni tiklash havolalari', async ({ page, api }) => {
    api.on('POST /api/auth/register', { status: 409, message: 'Bu email bilan foydalanuvchi allaqachon mavjud' }, 409)
    await page.goto('/register')
    await fillRegister(page)
    await expect(page.locator('.field-error')).toHaveText('Bu email bilan foydalanuvchi allaqachon mavjud')
    await expect(page.getByRole('link', { name: 'Shu email bilan kirish' })).toBeVisible()
    await expect(page.locator('.register-taken').getByRole('link', { name: 'Parolni unutdingizmi?' })).toHaveAttribute('href', '/forgot-password')
  })

  test('zaif parol: xabar parol maydoni ostida, tepada takrorlanmaydi', async ({ page, api }) => {
    const msg = "Parolda kamida bitta harf va bitta raqam bo'lsin"
    api.on('POST /api/auth/register', { status: 400, message: msg, fieldErrors: { password: msg } }, 400)
    await page.goto('/register')
    await fillRegister(page)
    await expect(page.locator('#password + .field-error, .field-invalid .field-error')).toHaveText(msg)
    await expect(page.getByText(msg)).toHaveCount(1)
  })

  test('pochta serveri ishlamasa: aniq xabar, "kod yubordik" deb aldamaydi', async ({ page, api }) => {
    const msg = "Tasdiqlash kodini yuborib bo'lmadi: email xizmatida nosozlik. Birozdan keyin urinib ko'ring yoki klinikaga qo'ng'iroq qiling"
    api.on('POST /api/auth/register', { status: 503, message: msg }, 503)
    await page.goto('/register')
    await fillRegister(page)
    await expect(page.getByRole('alert')).toContainText("Tasdiqlash kodini yuborib bo'lmadi")
    await expect(page).toHaveURL(/\/register/)
  })

  test('taklif havolasi: kod formada o\'zi yozilgan, noto\'g\'ri kod maydon ostida aytiladi', async ({ page, api }) => {
    const msg = "Bunday taklif kodi topilmadi. Kodni tekshiring yoki maydonni bo'sh qoldiring"
    api.on('POST /api/auth/register', (req) => {
      expect(req.postDataJSON().referralCode).toBe('ABCD1234')
      return { status: 400, message: msg, fieldErrors: { referralCode: msg } }
    }, 400)
    await page.goto('/register?ref=ABCD1234')
    await expect(page.getByLabel("Do'st taklif kodi (ixtiyoriy)")).toHaveValue('ABCD1234')
    await fillRegister(page)
    await expect(page.locator('.field-error')).toHaveText(msg)
  })

  test('kod sahifasi: noto\'g\'ri kod xabari, qayta yuborish 60 soniyadan keyin', async ({ page, api }) => {
    api.on('POST /api/auth/verify-email', { status: 400, message: "Kod noto'g'ri. Yana 4 marta urinish mumkin" }, 400)
    await page.goto('/verify-email?email=ali%40mail.uz')
    await expect(page.getByRole('button', { name: /Kodni qayta yuborish \(\d+ s\)/ })).toBeDisabled()
    await page.getByLabel('Kod').fill('111111')
    await expect(page.getByRole('alert')).toContainText('Yana 4 marta')
    await expect(page.getByLabel('Kod')).toHaveValue('')
  })
})

test.describe('admin: email sozlamasi', () => {
  test.use({ role: 'ADMIN' })

  test('bosh sahifada eslatma: email sozlanmagan', async ({ page, api }) => {
    api.on('GET /api/admin/system/mail', MAIL_OFF)
    await page.goto('/admin')
    await expect(page.getByText('Email sozlanmagan')).toBeVisible()
    await page.getByRole('link', { name: 'Sozlash' }).click()
    await expect(page).toHaveURL(/\/admin\/system/)
  })

  test('Gmail: sinov xati xatosi oddiy tilda, keyin saqlanadi va ishlaydi', async ({ page, api }) => {
    api.on('GET /api/admin/system/mail', MAIL_OFF)
    api.on('GET /api/admin/system', { backups: { available: false, files: [], totalBytes: 0 }, audit: { live: 0, archived: 0, retentionDays: 730 }, compose: 'docker compose' })
    let attempt = 0
    api.on('POST /api/admin/system/mail/test', (req) => {
      const body = req.postDataJSON()
      expect(body.settings.host).toBe('smtp.gmail.com')
      expect(body.settings.port).toBe(587)
      expect(body.settings.username).toBe('klinika@gmail.com')
      attempt += 1
      return attempt === 1
        ? { ok: false, to: 'klinika@gmail.com', message: "Gmail login yoki parolni qabul qilmadi. Oddiy parol emas, 16 belgili ilova paroli kerak", detail: '535-5.7.8 Username and Password not accepted' }
        : { ok: true, to: 'klinika@gmail.com', message: 'ok', detail: null }
    })
    api.on('PUT /api/admin/system/mail', (req) => {
      const body = req.postDataJSON()
      expect(body.enabled).toBe(true)
      expect(body.password).toBe('abcd efgh ijkl mnop')
      return { ...MAIL_OFF, source: 'admin', enabled: true, host: 'smtp.gmail.com', username: 'klinika@gmail.com', passwordSet: true, fromAddress: 'klinika@gmail.com', ready: true }
    })

    await page.goto('/admin/system')
    const panel = page.locator('#email')
    await expect(panel.getByText("Email o'chiq")).toBeVisible()
    await expect(panel.getByRole('button', { name: 'Gmail' })).toHaveAttribute('aria-pressed', 'true')
    await expect(panel.getByRole('link', { name: 'myaccount.google.com/apppasswords' })).toBeVisible()
    await panel.getByLabel('Login (email)').fill('klinika@gmail.com')
    await panel.getByLabel('Ilova paroli (16 belgi)').fill('abcd efgh ijkl mnop')

    await panel.getByRole('button', { name: 'Sinov xati yuborish' }).click()
    await expect(panel.getByRole('alert')).toContainText('16 belgili ilova paroli kerak')
    await panel.getByText('Server javobi').click()
    await expect(panel.getByText('535-5.7.8')).toBeVisible()

    await panel.getByRole('button', { name: 'Sinov xati yuborish' }).click()
    await expect(panel.getByText('Sinov xati klinika@gmail.com manziliga yuborildi')).toBeVisible()
    await panel.getByRole('button', { name: 'Saqlash' }).click()
    await expect(panel.getByText('Saqlandi. Email ishlayapti')).toBeVisible()
    await expect(panel.locator('.badge')).toHaveText('Ishlayapti')
    await expect(panel.getByRole('button', { name: '.env sozlamasiga qaytarish' })).toBeVisible()
  })
})

test.describe('admin: shifokor rasmi', () => {
  test.use({ role: 'ADMIN' })

  test('rasm tanlanadi, saqlashda yuklanadi', async ({ page }) => {
    let uploaded = null
    await page.route(/\/api\/admin\/doctors\/1\/photo$/, async (route) => {
      uploaded = route.request()
      await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify({ id: 1, fullName: 'Dilnoza Karimova', photoUrl: '/api/doctors/1/photo?v=abc' }) })
    })
    await page.goto('/admin/doctors')
    await page.getByRole('button', { name: 'Tahrirlash' }).first().click()
    const dialog = page.getByRole('dialog')
    await dialog.getByTestId('doctor-photo-input').setInputFiles({ name: 'rasm.png', mimeType: 'image/png', buffer: PNG })
    await expect(dialog.locator('img.avatar')).toHaveAttribute('src', /^blob:/)
    await expect(dialog.getByText('Rasm "Saqlash" bosilganda yuklanadi.')).toBeVisible()
    await dialog.getByRole('button', { name: 'Saqlash' }).click()
    await expect(page.getByText("ma'lumotlari saqlandi")).toBeVisible()
    expect(uploaded, 'rasm yuklash so\'rovi ketishi kerak').not.toBeNull()
    expect(uploaded.headers()['content-type']).toMatch(/^multipart\/form-data/)
    expect(uploaded.postDataBuffer().includes(Buffer.from('image/jpeg'))).toBe(true)
  })

  test('rasm fayl bo\'lmasa, aniq xabar', async ({ page }) => {
    await page.goto('/admin/doctors')
    await page.getByRole('button', { name: 'Tahrirlash' }).first().click()
    const dialog = page.getByRole('dialog')
    await dialog.getByTestId('doctor-photo-input').setInputFiles({ name: 'a.txt', mimeType: 'text/plain', buffer: Buffer.from('salom') })
    await expect(dialog.getByText('Rasm faylini tanlang (JPG yoki PNG)')).toBeVisible()
  })
})

test('shifokor rasmi ochilmasa, bosh harflar ko\'rinadi', async ({ page, api }) => {
  const list = structuredClone(samples['GET /api/doctors'].sample)
  list.content = [{ ...list.content[0], id: 7, fullName: 'Aziz Karimov', photoUrl: '/api/doctors/7/photo?v=yoq' }]
  api.on('GET /api/doctors', list)
  await page.goto('/doctors')
  await expect(page.locator('span.avatar').first()).toHaveText('AK')
})

test.describe('bemor: do\'stni taklif qilish havolasi', () => {
  test.use({ role: 'PATIENT' })

  test('havola nusxalanadi', async ({ page, context }) => {
    await context.grantPermissions(['clipboard-read', 'clipboard-write'])
    await page.goto('/profile')
    await page.getByRole('button', { name: 'Taklif havolasini nusxalash' }).click()
    await expect(page.getByRole('button', { name: 'Havola nusxalandi' })).toBeVisible()
    expect(await page.evaluate(() => navigator.clipboard.readText())).toMatch(/\/register\?ref=YANGI10$/)
  })
})
