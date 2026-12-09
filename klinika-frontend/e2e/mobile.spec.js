import { test, expect } from './support.js'

test('telefonda menyu ochiladi va sahifa gorizontal siljimaydi', async ({ page }) => {
  await page.goto('/')
  await page.getByRole('button', { name: 'Menyu' }).click()
  await expect(page.locator('#main-nav')).toBeVisible()
  const overflow = await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth)
  expect(overflow).toBeLessThanOrEqual(1)
})
