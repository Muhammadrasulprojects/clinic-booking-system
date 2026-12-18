import AxeBuilder from '@axe-core/playwright'
import { test, expect } from './support.js'

/**
 * Qulaylik (accessibility): har bir rolning asosiy sahifalarida jiddiy va kritik muammo bo'lmasligi kerak
 * (yorliqsiz maydon, o'qib bo'lmaydigan kontrast, nomsiz tugma va h.k.). WCAG 2.1 AA qoidalari.
 */
const PAGES = {
  null: ['/', '/doctors', '/login', '/register', '/forgot-password'],
  PATIENT: ['/my/appointments', '/my/health', '/profile', '/my/payments', '/my/certificates'],
  DOCTOR: ['/doctor', '/patients'],
  RECEPTIONIST: ['/reception', '/reception/cash', '/patients', '/patients/5'],
  LABORANT: ['/lab'],
  CASHIER: ['/reception/cash'],
  WAREHOUSE: ['/reception/stock'],
  ADMIN: ['/admin', '/admin/users', '/admin/system', '/admin/certificates'],
}

for (const [role, paths] of Object.entries(PAGES)) {
  test.describe(`qulaylik: ${role === 'null' ? 'mehmon' : role}`, () => {
    test.use({ role: role === 'null' ? null : role })
    for (const path of paths) {
      test(path, async ({ page, api }) => {
        await page.goto(path)
        await page.waitForLoadState('networkidle')
        const result = await new AxeBuilder({ page }).withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa']).analyze()
        const serious = result.violations.filter((v) => v.impact === 'serious' || v.impact === 'critical')
        const report = serious.map((v) => `${v.id}: ${v.help} (${v.nodes.slice(0, 3).map((n) => n.target.join(' ')).join(', ')})`)
        expect(report, `${path} sahifasidagi muammolar`).toEqual([])
        expect(api.calls.length).toBeGreaterThan(0)
      })
    }
  })
}
