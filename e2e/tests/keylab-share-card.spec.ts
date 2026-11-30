import { randomUUID } from 'node:crypto'
import { readFile } from 'node:fs/promises'
import { expect, test, type Page } from '@playwright/test'
import { createUser, deleteUser, newUser, signIn } from './support'
import { createDraft, markStockSoundsReady, setPublished, xsrf } from './keylab-support'

// US-11, end to end: My builds shows the build's share card, drawn by the API
// (BLD-08). Save image downloads the PNG; Copy link copies the build's link.
// The card is drawn again after a rename; a guest gets a public build's card
// and a 404 for a private one. BuildsMobile shows it in a sheet.
const member = newUser('keylab-share')
const token = `Sc${Date.now().toString(36)}`
const SOUNDS = '/bff/keylab/v1/assets/sounds/e2e-share/'
const API = '/bff/keylab/v1'
let sw = { id: '', slug: '', name: '' }

async function save(page: Page, name: string, visibility: 'public' | 'private'): Promise<{ id: string }> {
  const res = await page.request.post(`${API}/builds`, {
    data: {
      name,
      visibility,
      layout: '65',
      switch: { slug: sw.slug },
      mods: [{ slug: 'lube', level: 'light' }, { slug: 'case-foam' }, { slug: 'stabs' }],
      keycaps: { set: 'navy-sun' },
      case: { material: 'alu', color: '#2B4677', plate: 'brass', mount: 'gasket' },
    },
    headers: { 'Idempotency-Key': randomUUID(), 'X-XSRF-TOKEN': await xsrf(page) },
  })
  expect(res.status()).toBe(201)
  return res.json()
}

/** The share image on the page has loaded at the card's size (296 by 385, drawn twice as large). */
async function loadedCard(page: Page) {
  const img = page.getByTestId('share-image').last()
  await expect(img).toBeVisible()
  await expect
    .poll(() => img.evaluate((el) => (el as HTMLImageElement).complete && (el as HTMLImageElement).naturalWidth))
    .toBe(592)
  return img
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

test('My builds shows the share card; Save image downloads it and Copy link copies the link', async ({ browser, page, context }, info) => {
  await context.grantPermissions(['clipboard-read', 'clipboard-write'])
  await signIn(page, member)
  const name = `${token} Night Thock`
  const pub = await save(page, name, 'public')
  const priv = await save(page, `${token} Secret`, 'private')

  await page.setViewportSize({ width: 1440, height: 1200 })
  await page.goto('/keylab/builds')
  await page.getByTestId(`build-${pub.id}`).click()
  const panel = page.getByTestId('share-card')
  await expect(panel.getByRole('heading', { name: 'Share card' })).toBeVisible()
  await expect(panel).toContainText('The link opens a playable preview, so friends can hear the build too.')
  const img = await loadedCard(page)
  await expect(img).toHaveAttribute('alt', `Share card for ${name}`)
  await expect(img).toHaveAttribute('src', `${API}/builds/${pub.id}/share-image?v=1`)

  // Save image: the PNG as a download named after the build.
  const [download] = await Promise.all([page.waitForEvent('download'), panel.getByTestId('save-image').click()])
  expect(download.suggestedFilename()).toBe(`${token.toLowerCase()}-night-thock.png`)
  const file = await readFile(await download.path())
  expect(file.subarray(1, 4).toString('ascii')).toBe('PNG')

  // Copy link: the build's link, the page guests open (US-09).
  await panel.getByTestId('share-copy-link').click()
  await expect(panel.getByTestId('share-copy-link')).toHaveText('Link copied')
  expect(await page.evaluate(() => navigator.clipboard.readText())).toBe(new URL(`/keylab/b/${pub.id}`, page.url()).toString())
  await page.screenshot({ path: info.outputPath('share-desktop.png'), fullPage: true })

  // A rename draws a new card (version 2).
  const before = await (await page.request.get(`${API}/builds/${pub.id}/share-image`)).body()
  const field = page.getByLabel('Build name')
  await field.fill(`${name} II`)
  await field.press('Enter')
  await expect(page.getByTestId('builds-status')).toHaveText(`${name} II saved`)
  await expect(panel.getByTestId('share-image')).toHaveAttribute('src', `${API}/builds/${pub.id}/share-image?v=2`)
  await loadedCard(page)
  const after = await (await page.request.get(`${API}/builds/${pub.id}/share-image`)).body()
  expect(after.equals(before)).toBe(false)

  // A private build: the owner sees its card, and copying the link says friends cannot open it yet.
  await page.getByTestId(`build-${priv.id}`).click()
  await loadedCard(page)
  await panel.getByTestId('share-copy-link').click()
  await expect(panel.getByRole('status')).toHaveText('This build is private: turn on Public build so friends can open the link.')

  // A guest gets the public card and a 404 for the private one.
  const guestContext = await browser.newContext()
  const guest = await guestContext.newPage()
  const open = await guest.request.get(`${API}/builds/${pub.id}/share-image`)
  expect(open.status()).toBe(200)
  expect(open.headers()['content-type']).toBe('image/png')
  expect((await guest.request.get(`${API}/builds/${priv.id}/share-image`)).status()).toBe(404)
  await guestContext.close()

  // BuildsMobile: "Share card" opens the sheet; Escape closes it.
  await page.setViewportSize({ width: 390, height: 844 })
  await page.getByTestId(`build-${pub.id}`).click()
  await expect(panel).toBeHidden()
  await page.getByTestId('open-share').click()
  const sheet = page.getByTestId('share-sheet')
  await expect(sheet.getByRole('heading', { name: 'Share build card' })).toBeVisible()
  await loadedCard(page)
  await expect(sheet.getByTestId('save-image')).toBeVisible()
  await expect(sheet.getByTestId('share-copy-link')).toBeVisible()
  await page.screenshot({ path: info.outputPath('share-mobile.png') })
  await page.keyboard.press('Escape')
  await expect(sheet).toHaveCount(0)
})
