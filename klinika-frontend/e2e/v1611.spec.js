import { test, expect } from './support.js'

const iso = (offsetDays) => {
  const d = new Date(Date.now() + offsetDays * 86400000)
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

const cert = (over = {}) => ({
  id: 7, number: 'BM-2026-000007', token: 'a1b2c3d4e5f60718293a4b5c6d7e8f90', appointmentId: 3, patientId: 5, type: 'SICK_LEAVE',
  title: "Mehnatga layoqatsizlik ma'lumotnomasi", body: "Bemor 3 kun davomida ishga chiqmasligi tavsiya etiladi.",
  personName: 'Aliyev Vali Karimovich', doctorName: 'Karimov Anvar', specialty: 'Terapevt',
  validFrom: iso(-1), validTo: iso(1), issuedAt: `${iso(-1)}T10:30:00`, revoked: false, revokedReason: null, revokedAt: null, ...over,
})

test('tekshiruv sahifasi: haqiqiy ma\'lumotnoma to\'liq karta bilan', async ({ page, api }) => {
  api.on('GET /api/verify/a1b2c3d4e5f6', { found: true, valid: true, number: 'BM-2026-000007', title: "Mehnatga layoqatsizlik ma'lumotnomasi",
    personMasked: 'A***** V*****', doctorName: 'Karimov Anvar', specialty: 'Terapevt', validFrom: iso(-1), validTo: iso(1),
    issuedAt: `${iso(-1)}T10:30:00`, revoked: false, revokedAt: null, type: 'SICK_LEAVE', state: 'VALID' })
  await page.goto('/verify/a1b2c3d4e5f6')
  await expect(page.getByText("Ma'lumotnoma haqiqiy")).toBeVisible()
  await expect(page.getByText('A***** V*****')).toBeVisible()
  await expect(page.getByText('№ BM-2026-000007')).toBeVisible()
  await expect(page.locator('.cert-validity-bar')).toBeVisible()
  await expect(page.getByText(/Yana \d+ kun amal qiladi/)).toBeVisible()
  // Ochiq sahifada hujjat matni (tashxis bo'lishi mumkin) ko'rsatilmaydi
  await expect(page.getByText('Hujjat matni')).toHaveCount(0)
})

test('tekshiruv sahifasi: topilmasa maslahatlar chiqadi', async ({ page, api }) => {
  api.on('GET /api/verify/zzz', { found: false, valid: false, state: 'NOT_FOUND' })
  await page.goto('/verify/zzz')
  await expect(page.getByText("✗ Bunday ma'lumotnoma topilmadi.")).toBeVisible()
  await expect(page.getByText(/QR-kodni qayta skanerlang/)).toBeVisible()
})

test.describe('bemor', () => {
  test.use({ role: 'PATIENT' })

  test('ma\'lumotnoma bosilganda batafsil karta (holat, matn, QR)', async ({ page, api }) => {
    api.on('GET /api/appointments/certificates', [cert(), cert({ id: 8, number: 'BM-2026-000008', token: 'ffff0000ffff0000ffff0000ffff0000',
      revoked: true, revokedAt: `${iso(0)}T09:00:00`, revokedReason: 'Xato kiritilgan', title: "Tashrif haqida ma'lumotnoma" })])
    await page.goto('/my/certificates')
    await page.getByRole('button', { name: /Mehnatga layoqatsizlik/ }).click()
    const dialog = page.getByRole('dialog')
    await expect(dialog.getByText("Ma'lumotnoma haqiqiy")).toBeVisible()
    await expect(dialog.getByText('Hujjat matni')).toBeVisible()
    await expect(dialog.locator('.cert-qr img')).toHaveAttribute('src', /^data:image\/svg\+xml/)
    await expect(dialog.getByRole('link', { name: 'Tekshirish sahifasi' })).toHaveAttribute('href', '/verify/a1b2c3d4e5f60718293a4b5c6d7e8f90')
    await dialog.getByRole('button', { name: 'Yopish' }).first().click()
    await page.getByRole('button', { name: /Tashrif haqida/ }).click()
    await expect(page.getByRole('dialog').getByText("Ma'lumotnoma bekor qilingan")).toBeVisible()
    await expect(page.getByRole('dialog').getByText('Xato kiritilgan')).toBeVisible()
  })

  test('hisob-fakturalar: qarz, filtr va to\'lovlar tarixi', async ({ page, api }) => {
    const base = { appointmentId: 3, patientId: 5, accountName: 'Ali Valiyev', patientName: 'Ali Valiyev', doctorName: 'Karimov Anvar',
      amount: 150000, discount: 0, createdAt: '2026-12-10T10:00:00', appointmentAt: '2026-12-10T10:00:00' }
    api.on('GET /api/appointments/invoices', [
      { ...base, id: 11, description: 'Konsultatsiya', payable: 150000, paid: 100000, debt: 50000, status: 'PARTIAL' },
      { ...base, id: 12, description: 'EKG', payable: 90000, paid: 90000, debt: 0, status: 'PAID' },
    ])
    api.on('GET /api/appointments/invoices/11', { ...base, id: 11, description: 'Konsultatsiya', payable: 150000, paid: 100000, debt: 50000,
      status: 'PARTIAL', payments: [{ id: 1, amount: 100000, method: 'CARD', paidAt: '2026-12-10T10:40:00', receivedByName: 'Kassir Olim', note: null }] })
    await page.goto('/my/payments')
    await expect(page.getByRole('heading', { name: 'Hisob-fakturalar' })).toBeVisible()
    await expect(page.locator('.kpi').filter({ hasText: 'Qarz' })).toContainText('50 000')
    await page.getByRole('tab', { name: /Qarzdor/ }).click()
    await expect(page.locator('.invoice-card')).toHaveCount(1)
    await page.locator('.invoice-card').first().click()
    const dialog = page.getByRole('dialog')
    await expect(dialog.getByText("To'lovlar tarixi")).toBeVisible()
    await expect(dialog.getByText(/To'landi: 100 000/)).toBeVisible()
    await expect(dialog.getByText(/Kassir Olim/)).toBeVisible()
    await expect(dialog.getByRole('button', { name: 'Kvitansiya (PDF)' })).toBeVisible()
  })

  test('profilda hisoblar bo\'limi doim ko\'rinadi va kalendar namunasi bor', async ({ page, api }) => {
    api.on('GET /api/appointments/invoices', [])
    await page.goto('/profile')
    await expect(page.getByRole('heading', { name: "Hisoblar va to'lovlar" })).toBeVisible()
    await expect(page.getByRole('link', { name: 'Hisob-fakturalarni ochish' })).toHaveAttribute('href', '/my/payments')
    await expect(page.getByText("Kalendarda shunday ko'rinadi")).toBeVisible()
  })
})

test.describe('laborant', () => {
  test.use({ role: 'LABORANT' })

  test('buyurtmani sababi bilan bekor qiladi', async ({ page, api }) => {
    const order = { id: 41, kind: 'LAB', appointmentId: 3, appointmentAt: '2026-12-16T10:00:00', patientName: 'Ali Valiyev',
      doctorName: 'Karimov Anvar', title: 'Biokimyo', note: null, status: 'ORDERED', createdAt: '2026-12-16T09:00:00', patientId: 5 }
    api.on('GET /api/lab/orders', [order])
    api.on('GET /api/lab/orders/cancelled', [])
    api.on('POST /api/lab/orders/41/cancel', (req) => {
      expect(req.postDataJSON()).toEqual({ reason: 'Bemor kelmadi' })
      return { ...order, status: 'CANCELLED', cancelReason: 'Bemor kelmadi', cancelledAt: '2026-12-16T11:00:00' }
    })
    await page.goto('/lab')
    await page.getByRole('button', { name: 'Bekor qilish' }).click()
    const dialog = page.getByRole('dialog', { name: 'Buyurtmani bekor qilish' })
    await expect(dialog.getByRole('button', { name: 'Bekor qilish' })).toBeDisabled()
    await dialog.getByRole('button', { name: 'Bemor kelmadi' }).click()
    await dialog.getByRole('button', { name: 'Bekor qilish' }).click()
    await expect(page.getByText('Ali Valiyev: buyurtma bekor qilindi, bemorga xabar yuborildi')).toBeVisible()
    expect(api.called('POST /api/lab/orders/41/cancel')).toBe(true)
  })
})

test.describe('admin', () => {
  test.use({ role: 'ADMIN' })

  test('ma\'lumotnomalar ro\'yxati: bosilganda karta va bekor qilish', async ({ page, api }) => {
    api.on('GET /api/admin/certificates', { content: [cert()], page: 0, size: 30, totalElements: 1, totalPages: 1 })
    api.on('POST /api/admin/certificates/7/revoke', (req) => {
      expect(req.postDataJSON()).toEqual({ reason: 'Soxta deb shikoyat' })
      return cert({ revoked: true, revokedReason: 'Soxta deb shikoyat' })
    })
    await page.goto('/admin/certificates')
    await page.getByRole('button', { name: /BM-2026-000007/ }).click()
    const dialog = page.getByRole('dialog')
    await expect(dialog.getByText("Ma'lumotnoma haqiqiy")).toBeVisible()
    await dialog.getByRole('button', { name: 'Bekor qilish' }).click()
    await dialog.getByLabel('Bekor qilish sababi').fill('Soxta deb shikoyat')
    await dialog.getByRole('button', { name: 'Bekor qilish' }).click()
    await expect(page.getByText("BM-2026-000007 ma'lumotnomasi bekor qilindi")).toBeVisible()
  })
})

test.describe('shifokor', () => {
  test.use({ role: 'DOCTOR' })

  test('XKT-10: ruscha qidiruv ro\'yxat chiqaradi, klaviatura bilan tanlanadi; topilmasa aytiladi', async ({ page, api }) => {
    api.on('GET /api/doctor/icd10', (req, url) => (url.searchParams.get('q') === 'гипер'
      ? [{ code: 'I10', name: 'Birlamchi arterial gipertenziya' }, { code: 'I11', name: 'Yurak zararlanishi bilan gipertoniya kasalligi' }]
      : []))
    await page.goto('/doctor')
    await page.getByRole('button', { name: /Qabulni boshlash|Tibbiy karta|Kartani to'ldirish/ }).first().click()
    const dialog = page.getByRole('dialog')
    const code = dialog.getByLabel('XKT-10 kodi')
    await code.fill('гипер')
    await expect(dialog.getByRole('listbox').getByRole('option')).toHaveCount(2)
    await code.press('ArrowDown')
    await code.press('Enter')
    await expect(code).toHaveValue('I10')
    await code.fill('qwerty')
    await expect(dialog.getByText(/Mos kod topilmadi/)).toBeVisible()
  })
})
