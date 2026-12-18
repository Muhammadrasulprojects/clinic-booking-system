import { readFileSync } from 'node:fs'
import { test as base, expect } from '@playwright/test'

/**
 * API soxtasi. Har bir backend manzili uchun namunaviy javob fixtures/api-samples.json da (backend DTO'laridan
 * yig'ilgan). Test o'ziga kerakli javoblarni `api.on('GET /api/...', body)` bilan almashtiradi va
 * `api.calls` orqali qaysi so'rov ketganini tekshiradi.
 */
const samples = JSON.parse(readFileSync(new URL('./fixtures/api-samples.json', import.meta.url), 'utf8'))
// Soxta backend versiyasi sayt kutgan versiya bilan bir xil (aks holda "eski backend" ogohlantirishi chiqadi)
const statusSource = readFileSync(new URL('../src/components/BackendStatus.jsx', import.meta.url), 'utf8')
const APP_VERSION = process.env.APP_VERSION ?? statusSource.match(/EXPECTED_VERSION = '([^']+)'/)[1]
const APP_SCHEMA = Number(statusSource.match(/EXPECTED_SCHEMA = (\d+)/)[1])
const routes = Object.entries(samples).map(([key, v]) => {
  const [method, path] = key.split(' ')
  const re = new RegExp('^' + path.replace(/[.]/g, '\\.').replace(/\{[^}]+\}/g, '[^/]+') + '$')
  return { method, re, sample: v.sample }
})

const ALL = ['APPOINTMENTS', 'CASH', 'REFUNDS', 'PACKAGES', 'CRM', 'STOCK', 'REPORTS']
const PEOPLE = {
  PATIENT: [5, 'Dilnoza Karimova', []],
  DOCTOR: [3, 'Aziz Karimov', ['STOCK']],
  RECEPTIONIST: [11, 'Madina Rasulova', ALL],
  LABORANT: [12, 'Jasur Toshmatov', []],
  CASHIER: [13, 'Nodira Alieva', ['CASH', 'REFUNDS']],
  WAREHOUSE: [14, 'Rustam Sobirov', ['STOCK']],
  ADMIN: [1, 'Administrator', ALL],
}

export function userFor(role, extra = {}) {
  const [id, fullName, permissions] = PEOPLE[role]
  return {
    id, fullName, role, permissions, email: `${role.toLowerCase()}@baxamed.uz`, phone: '+998901234567', lang: 'uz',
    telegramLinked: false, twoFactorEnabled: true, demo: false, mustChangePassword: false, ...extra,
  }
}

const json = (body, status = 200) => ({ status, contentType: 'application/json', body: JSON.stringify(body) })

export const test = base.extend({
  /** role: null (mehmon) yoki 'PATIENT' va hokazo; test.use({ role: 'ADMIN' }) bilan beriladi. */
  role: [null, { option: true }],
  // auto: API soxtasi har bir testda yoqiladi (test `api` ni so'ramasa ham), aks holda so'rovlar haqiqiy backendga ketadi
  api: [async ({ page, role }, use) => {
    const overrides = new Map()
    const calls = []
    const api = {
      calls,
      on(key, body, status = 200) {
        overrides.set(key, { body, status })
      },
      called: (key) => calls.some((c) => c === key || c.startsWith(key + '?')),
    }
    await page.route((url) => url.pathname.startsWith('/api/'), async (route) => {
      const req = route.request()
      const url = new URL(req.url())
      const key = `${req.method()} ${url.pathname}`
      calls.push(key + url.search)
      if (overrides.has(key)) {
        const o = overrides.get(key)
        if (o.status === 204) return route.fulfill({ status: 204, body: '' })
        return route.fulfill(json(typeof o.body === 'function' ? o.body(req, url) : o.body, o.status))
      }
      if (url.pathname === '/api/version') return route.fulfill(json({ version: APP_VERSION, schema: APP_SCHEMA }))
      if (url.pathname.endsWith('/stream')) {
        return route.fulfill({ status: 200, contentType: 'text/event-stream', body: 'event: ready\ndata: {}\n\n' })
      }
      if (url.pathname === '/api/auth/refresh') {
        return role
          ? route.fulfill(json({ token: 'h.' + Buffer.from(JSON.stringify({ sub: '1' })).toString('base64') + '.s', user: userFor(role) }))
          : route.fulfill(json({ message: 'Kirish kerak' }, 401))
      }
      if (url.pathname === '/api/me' && req.method() === 'GET' && role) return route.fulfill(json(userFor(role)))
      if (url.pathname === '/api/errors') return route.fulfill({ status: 204, body: '' })
      const r = routes.find((x) => x.method === req.method() && x.re.test(url.pathname))
      if (!r) return route.fulfill(json({ message: 'Topilmadi' }, 404))
      if (r.sample === null) return route.fulfill({ status: req.method() === 'GET' ? 200 : 204, body: '' })
      return route.fulfill(json(r.sample))
    })
    // Kutilmagan brauzer xatolari test natijasiga ta'sir qilsin
    const errors = []
    page.on('pageerror', (e) => errors.push(e.message))
    await use(api)
    expect(errors, 'sahifada JavaScript xatosi bo\'lmasligi kerak').toEqual([])
  }, { auto: true }],
})

export { expect }
