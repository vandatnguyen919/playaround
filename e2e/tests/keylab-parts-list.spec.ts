import { randomUUID } from 'node:crypto'
import { expect, test, type Page } from '@playwright/test'
import { createUser, deleteUser, newUser, signIn } from './support'
import { createDraft, markStockSoundsReady, setPublished, xsrf } from './keylab-support'

// US-10, end to end: My builds lists what to buy for the picked build (BLD-07):
// case, plate, PCB, switches with 4 spares, keycaps, stabilizers and each mod,
// with quantities. Copy list copies it as plain text; shops are a placeholder.
const member = newUser('keylab-parts')
const token = `Pl${Date.now().toString(36)}`
const SOUNDS = '/bff/keylab/v1/assets/sounds/e2e-parts/'
const API = '/bff/keylab/v1'
let sw = { id: '', slug: '', name: '' }

async function save(page: Page, name: string, visibility: 'public' | 'private'): Promise<{ id: string }> {
  const res = await page.request.post(`${API}/builds`, {
    data: {
      name,
      visibility,
      layout: '65',
      switch: { slug: sw.slug },
      mods: [{ slug: 'lube', level: 'light' }, { slug: 'case-foam' }],
      keycaps: { set: 'navy-sun' },
      case: { material: 'alu', color: '#2B4677', plate: 'brass', mount: 'gasket' },
    },
    headers: { 'Idempotency-Key': randomUUID(), 'X-XSRF-TOKEN': await xsrf(page) },
  })
  expect(res.status()).toBe(201)
  return res.json()
}

test.beforeAll(async ({ browser }) => {
  await createUser(member, ['keylab-editor'])
  const page = await browser.newPage()
  await signIn(page, member)
  sw = await createDraft(page, { name: `${token} Milk`, type: 'linear', profile: 'deep', forceG: 50 })
  markStockSoundsReady(sw.id, token.toLowerCase(), SOUNDS)
  expect(await setPublished(page, sw.id, true)).toBe(200)
  await page.close()
})

test.afterAll(async ({ browser }) => {
  const page = await browser.newPage()
  await signIn(page, member)
  if (sw.id) await setPublished(page, sw.id, false)
  await page.close()
  await deleteUser(member.email)
})

test('My builds lists the parts with quantities, and Copy list copies them as text', async ({ browser, page, context }, info) => {
  await context.grantPermissions(['clipboard-read', 'clipboard-write'])
  await signIn(page, member)
  const build = await save(page, `${token} Night Thock`, 'private')

  await page.setViewportSize({ width: 1440, height: 1300 })
  await page.goto('/keylab/builds')
  await page.getByTestId(`build-${build.id}`).click()
  const list = page.getByTestId('parts-list')
  await expect(list.getByRole('heading', { name: 'Parts list' })).toBeVisible()
  const rows = list.getByTestId('part-row')
  await expect(rows).toHaveCount(8)
  const lines = [
    ['1×', '65% aluminum case', 'Gasket mount'],
    ['1×', 'Brass plate', '65%'],
    ['1×', '65% hot-swap PCB', 'required'],
    ['72×', `${token} Milk switches`, '68 + 4 spare'],
    ['1 set', 'Keycaps · Navy Sun', 'PBT · Cherry'],
    ['1 set', 'Stabilizers', '3× 2u · 1× 6.25u'],
    ['1×', 'Light lube', 'mod'],
    ['1×', 'Case foam', 'mod'],
  ]
  for (const [i, [q, name, note]] of lines.entries()) {
    await expect(rows.nth(i)).toContainText(q)
    await expect(rows.nth(i)).toContainText(name)
    await expect(rows.nth(i)).toContainText(note)
  }
  await expect(list).toContainText('Prices and shops: coming soon')

  await list.getByTestId('copy-list').click()
  await expect(list.getByTestId('copy-list')).toHaveText('Copied')
  // Windows' clipboard turns each line break into CRLF.
  expect((await page.evaluate(() => navigator.clipboard.readText())).replace(/\r\n/g, '\n')).toBe(
    lines.map(([q, name, note]) => `${q} ${name} (${note})`).join('\n'),
  )
  await list.scrollIntoViewIfNeeded()
  await page.screenshot({ path: info.outputPath('parts-desktop.png'), fullPage: true })

  // The list is private with the build: someone else gets a 404.
  const guestContext = await browser.newContext()
  expect((await guestContext.request.get(`http://localhost:5174${API}/builds/${build.id}/parts-list`)).status()).toBe(404)
  await guestContext.close()

  await page.setViewportSize({ width: 390, height: 844 })
  await list.scrollIntoViewIfNeeded()
  await expect(rows).toHaveCount(8)
  await page.screenshot({ path: info.outputPath('parts-mobile.png'), fullPage: true })
})
