import { randomUUID } from 'node:crypto'
import { expect, test, type Page } from '@playwright/test'
import { createUser, deleteUser, newUser, signIn } from './support'
import { createDraft, markStockSoundsReady, setPublished, xsrf } from './keylab-support'

// US-09, end to end: a build's link /keylab/b/:id. A guest (no session)
// opens a public build (BLD-03) and its keys play the build's sound recipe
// (BLD-10); a private build is "not found" to anyone else. The gateway serves
// the link preview tags (title, share image) in the HTML on :8181, where the
// built SPA is served; Vite on :5174 serves the page itself.
const member = newUser('keylab-shared')
const token = `Sh${Date.now().toString(36)}`
const SOUNDS = '/bff/keylab/v1/assets/sounds/e2e-shared/'
const API = '/bff/keylab/v1'
const GATEWAY = process.env.GATEWAY_URL ?? 'http://localhost:8181'
let sw = { id: '', slug: '', name: '' }

type Played = { stroke: string; url: string; filters: Record<string, number>; meter: { word: string } }

/** A tiny silent WAV, so the browser can decode and "play" a take. */
function wav(): Buffer {
  const samples = 480
  const b = Buffer.alloc(44 + samples * 2)
  b.write('RIFF', 0)
  b.writeUInt32LE(36 + samples * 2, 4)
  b.write('WAVE', 8)
  b.write('fmt ', 12)
  b.writeUInt32LE(16, 16)
  b.writeUInt16LE(1, 20)
  b.writeUInt16LE(1, 22)
  b.writeUInt32LE(48000, 24)
  b.writeUInt32LE(96000, 28)
  b.writeUInt16LE(2, 32)
  b.writeUInt16LE(16, 34)
  b.write('data', 36)
  b.writeUInt32LE(samples * 2, 40)
  return b
}

/** Serves the takes, collects played strokes and lists every BLD-10 request. */
async function listen(page: Page): Promise<{ recipes: string[] }> {
  await page.route(`**${SOUNDS}**`, (route) => route.fulfill({ status: 200, contentType: 'audio/wav', body: wav() }))
  await page.addInitScript(() => {
    const w = window as unknown as { played: unknown[] }
    w.played = []
    window.addEventListener('keylab-sound', (e) => w.played.push((e as CustomEvent).detail))
  })
  const recipes: string[] = []
  page.on('request', (r) => {
    if (r.url().includes('/v1/sound-recipe')) recipes.push(new URL(r.url()).search)
  })
  return { recipes }
}

const played = (page: Page) => page.evaluate(() => (window as unknown as { played: Played[] }).played)
const clearPlayed = (page: Page) => page.evaluate(() => ((window as unknown as { played: Played[] }).played.length = 0))

/** BLD-02 straight through the API. */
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
  // The member is also an editor, only to publish the switch the build uses.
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

test("a guest opens a public build's link and hears its recipe; a private one is not found", async ({ browser, page }, info) => {
  await signIn(page, member)
  const name = `${token} Night Thock`
  const pub = await save(page, name, 'public')
  const secret = `${token} Secret`
  const priv = await save(page, secret, 'private')

  // The owner finds the link on My builds.
  await page.setViewportSize({ width: 1440, height: 1200 })
  await page.goto('/keylab/builds')
  await page.getByTestId(`build-${pub.id}`).click()
  await expect(page.getByTestId('build-link').first()).toHaveAttribute('href', `/keylab/b/${pub.id}`)
  await page.getByTestId(`build-${priv.id}`).click()
  await expect(page.getByTestId('build-link')).toHaveCount(0)

  // A guest: a fresh context with no session.
  const guestContext = await browser.newContext()
  const guest = await guestContext.newPage()
  const { recipes } = await listen(guest)
  await guest.setViewportSize({ width: 1440, height: 1000 })
  await guest.goto(`/keylab/b/${pub.id}`)
  await expect(guest.getByRole('heading', { name: `Hear ${name}` })).toBeVisible()
  await expect(guest).toHaveTitle(`${name} · KeyLab`)
  const card = guest.getByTestId('build-card').first()
  await expect(card).toContainText(`${token} Milk`)
  await expect(card).toContainText('Light lube')
  await expect(card).toContainText('Case foam')
  await expect(card).toContainText('Navy Sun')
  await expect(card).toContainText('Aluminum · gasket · brass')
  await expect(guest.getByTestId('meter-word')).not.toHaveText('…')

  // The recipe asked for is the build's: switch, mods, keycaps and case.
  expect(recipes).toHaveLength(1)
  const asked = new URLSearchParams(recipes[0])
  expect(asked.get('switch')).toBe(sw.slug)
  expect(asked.getAll('mod').sort()).toEqual(['case-foam', 'lube:light'])
  expect(asked.get('keycap_set')).toBe('navy-sun')
  expect(asked.get('case_material')).toBe('alu')
  expect(asked.get('plate')).toBe('brass')
  expect(asked.get('mount')).toBe('gasket')
  const recipe = await (await guest.request.get(`${API}/sound-recipe${recipes[0]}`)).json()

  // "Play a key" plays one key, press then release, through the recipe's filters.
  await guest.getByRole('button', { name: 'Play a key' }).click()
  await expect.poll(async () => (await played(guest)).map((p) => p.stroke)).toEqual(['press', 'release'])
  for (const p of await played(guest)) {
    expect(p.url).toContain(SOUNDS)
    expect(p.filters).toEqual(recipe.filters)
    expect(p.meter.word).toBe(recipe.meter.word)
  }
  // The computer's keyboard plays it too.
  await clearPlayed(guest)
  await guest.keyboard.down('KeyJ')
  await guest.keyboard.up('KeyJ')
  await expect.poll(async () => (await played(guest)).map((p) => p.stroke)).toEqual(['press', 'release'])
  await expect(guest.getByText('This sound could not be played.')).toHaveCount(0)
  expect(recipes).toHaveLength(1)
  await guest.screenshot({ path: info.outputPath('shared-desktop.png'), fullPage: true })

  await guest.setViewportSize({ width: 390, height: 844 })
  await expect(guest.getByTestId('build-card').last()).toBeVisible()
  await guest.screenshot({ path: info.outputPath('shared-mobile.png'), fullPage: true })

  // A private build: the same "not found" as an unknown id, and its name never shows.
  await guest.setViewportSize({ width: 1440, height: 1000 })
  await guest.goto(`/keylab/b/${priv.id}`)
  await expect(guest.getByRole('heading', { name: 'Build not found' })).toBeVisible()
  await expect(guest.getByText('This build is private, was deleted, or the link is wrong.')).toBeVisible()
  await expect(guest.getByText(secret)).toHaveCount(0)
  await guest.screenshot({ path: info.outputPath('shared-not-found.png'), fullPage: true })
  await guest.goto(`/keylab/b/${randomUUID()}`)
  await expect(guest.getByRole('heading', { name: 'Build not found' })).toBeVisible()

  // Its owner still opens it.
  await page.goto(`/keylab/b/${priv.id}`)
  await expect(page.getByRole('heading', { name: `Hear ${secret}` })).toBeVisible()

  // Link preview: the gateway writes the title and share image into the HTML
  // of a public build's link, and leaves a private one's page plain.
  const html = await (await guest.request.get(`${GATEWAY}/keylab/b/${pub.id}`)).text()
  expect(html).toContain(`<title>${name} · KeyLab</title>`)
  expect(html).toContain(`<meta property="og:title" content="${name}" />`)
  expect(html).toMatch(new RegExp(`<meta property="og:image" content="[^"]+/bff/keylab/v1/builds/${pub.id}/share-image" />`))
  expect(html).toContain('<meta name="twitter:card" content="summary_large_image" />')
  // The share image itself (BLD-08, US-11) opens for a guest.
  const image = html.match(/<meta property="og:image" content="([^"]+)" \/>/)?.[1] ?? ''
  const shareImage = await guest.request.get(new URL(image).pathname)
  expect(shareImage.status()).toBe(200)
  expect(shareImage.headers()['content-type']).toBe('image/png')
  const plain = await (await guest.request.get(`${GATEWAY}/keylab/b/${priv.id}`)).text()
  expect(plain).not.toContain('og:image')
  expect(plain).not.toContain(secret)

  await guestContext.close()
})
