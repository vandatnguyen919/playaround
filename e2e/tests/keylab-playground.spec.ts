import { randomUUID } from 'node:crypto'
import { expect, test, type Page } from '@playwright/test'
import { createUser, deleteUser, newUser, signIn } from './support'
import { createDraft, markStockSoundsReady, setPublished, xsrf } from './keylab-support'

// US-14, end to end: the sound playground plays any public or own build by
// id (?build=, BLD-03) through its recipe (BLD-10). The board's keys, the
// computer's keyboard and the typing field all play it, at the page's
// volume and room, which the browser keeps; the desk pad starts on the
// build's own. Without an id it plays the build being made.
const member = newUser('keylab-playground')
const other = newUser('keylab-playground-other')
const token = `Pg${Date.now().toString(36)}`
const SOUNDS = '/bff/keylab/v1/assets/sounds/e2e-playground/'
const API = '/bff/keylab/v1'
let sw = { id: '', slug: '', name: '' }

type Played = { stroke: string; url: string; filters: { reverbMix: number }; volume: number; reverbMix: number }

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

/** Runs `act` and waits for one press and one release; returns them. */
async function playOne(page: Page, act: () => Promise<unknown>): Promise<Played[]> {
  await clearPlayed(page)
  await act()
  await expect.poll(async () => (await played(page)).map((p) => p.stroke)).toEqual(['press', 'release'])
  return played(page)
}

/** BLD-02 straight through the API. */
async function save(page: Page, name: string, visibility: 'public' | 'private', deskPad?: string): Promise<{ id: string }> {
  const res = await page.request.post(`${API}/builds`, {
    data: {
      name,
      visibility,
      layout: '65',
      switch: { slug: sw.slug },
      mods: [{ slug: 'lube', level: 'light' }, { slug: 'case-foam' }],
      keycaps: { set: 'navy-sun' },
      case: { material: 'alu', color: '#2B4677', plate: 'brass', mount: 'gasket' },
      ...(deskPad ? { deskPad } : {}),
    },
    headers: { 'Idempotency-Key': randomUUID(), 'X-XSRF-TOKEN': await xsrf(page) },
  })
  expect(res.status()).toBe(201)
  return res.json()
}

let mine = { id: '' }
let theirsPublic = { id: '' }
let theirsPrivate = { id: '' }

test.beforeAll(async ({ browser }) => {
  // The member is also an editor, only to publish the switch the builds use.
  await createUser(member, ['keylab-editor'])
  await createUser(other)
  const page = await browser.newPage()
  await signIn(page, member)
  sw = await createDraft(page, { name: `${token} Milk`, type: 'linear', profile: 'deep', forceG: 50 })
  markStockSoundsReady(sw.id, token.toLowerCase(), SOUNDS)
  expect(await setPublished(page, sw.id, true)).toBe(200)
  mine = await save(page, `${token} Mine`, 'private', 'walnut')
  await page.close()

  const theirs = await browser.newPage()
  await signIn(theirs, other)
  theirsPublic = await save(theirs, `${token} Theirs`, 'public')
  theirsPrivate = await save(theirs, `${token} Hidden`, 'private')
  await theirs.close()
})

test.afterAll(async ({ browser }) => {
  const page = await browser.newPage()
  await signIn(page, member)
  if (sw.id) await setPublished(page, sw.id, false)
  await page.close()
  await deleteUser(member.email)
  await deleteUser(other.email)
})

test('my own private build plays from its id: board taps, the keyboard and the typing field, at the kept volume and room', async ({ page }, info) => {
  const { recipes } = await listen(page)
  await signIn(page, member)
  await page.setViewportSize({ width: 1440, height: 1100 })

  // My builds opens it with "Type on it".
  await page.goto('/keylab/builds')
  await page.getByTestId(`build-${mine.id}`).click()
  await page.getByTestId('type-on-it').first().click()
  await expect(page).toHaveURL(new RegExp(`/keylab/playground\\?build=${mine.id}$`))
  await expect(page.getByRole('heading', { name: 'SOUND PLAYGROUND' })).toBeVisible()
  await expect(page.getByTestId('playground-build')).toHaveText(`${token} MINE · ${token} MILK · LIGHT LUBE · CASE FOAM · BRASS`.toUpperCase())
  // The desk pad starts on the build's own.
  await expect(page.getByTestId('desk-pad')).toHaveAttribute('data-pad', 'walnut')
  await expect(page.getByRole('button', { name: 'Desk pad: Walnut desk' })).toBeVisible()

  // The recipe asked for is the build's.
  await expect.poll(() => recipes.length).toBe(1)
  const asked = new URLSearchParams(recipes[0])
  expect(asked.get('switch')).toBe(sw.slug)
  expect(asked.getAll('mod').sort()).toEqual(['case-foam', 'lube:light'])
  expect(asked.get('plate')).toBe('brass')
  const recipe = await (await page.request.get(`${API}/sound-recipe${recipes[0]}`)).json()
  await expect(page.getByText('Loading the sound…')).toHaveCount(0)

  // A tap on the board: 80% volume and the build's own room to start.
  const keyboard = page.getByTestId('keyboard').first()
  let strokes = await playOne(page, async () => {
    await keyboard.getByRole('button', { name: 'Q', exact: true }).hover()
    await page.mouse.down()
    await page.mouse.up()
  })
  for (const p of strokes) {
    expect(p.url).toContain(SOUNDS)
    expect(p.volume).toBe(0.8)
    expect(p.reverbMix).toBe(recipe.filters.reverbMix)
  }
  await expect(page.getByText('80%')).toBeVisible()

  // The computer's keyboard, outside the field.
  strokes = await playOne(page, async () => {
    await page.keyboard.down('KeyJ')
    await page.keyboard.up('KeyJ')
  })
  expect(strokes).toHaveLength(2)

  // The typing field: each key plays and the test counts it.
  const field = page.getByLabel('Click here and type the line above on your own keyboard')
  await field.click()
  await playOne(page, () => page.keyboard.press('q'))
  await expect(page.getByTestId('progress')).toHaveText('1/44')
  await playOne(page, () => page.keyboard.press('x'))
  await expect(page.getByTestId('accuracy')).toHaveText('50%')

  // Volume 30% and a dry room: the next stroke plays with them...
  await page.locator('#pg-vol').fill('30')
  await page.locator('#pg-room').fill('0')
  await expect(page.getByText('DRY')).toBeVisible()
  strokes = await playOne(page, async () => {
    await page.keyboard.down('KeyK')
    await page.keyboard.up('KeyK')
  })
  for (const p of strokes) {
    expect(p.volume).toBe(0.3)
    expect(p.reverbMix).toBe(0)
  }
  // ...and are kept for the next visit.
  await page.reload()
  await expect(page.locator('#pg-vol')).toHaveValue('30')
  await expect(page.getByText('30%')).toBeVisible()
  await expect(page.getByText('Loading the sound…')).toHaveCount(0)
  strokes = await playOne(page, async () => {
    await page.keyboard.down('KeyL')
    await page.keyboard.up('KeyL')
  })
  expect(strokes[0].volume).toBe(0.3)

  // Another pad from the tray.
  await page.getByRole('button', { name: 'Desk pad: Walnut desk' }).click()
  await page.getByRole('radio', { name: 'Dots' }).click()
  await expect(page.getByTestId('desk-pad')).toHaveAttribute('data-pad', 'dots')

  // Free type and an ambient.
  await page.getByRole('radio', { name: 'Free type' }).click()
  await expect(page.getByTestId('progress')).toHaveCount(0)
  await expect(page.getByLabel('Click here and type anything')).toBeVisible()
  await page.getByRole('radio', { name: 'Night' }).first().click()
  await expect(page.getByTestId('playground')).toHaveClass(/amb-night/)
  await page.getByRole('radio', { name: 'Off' }).first().click()
  await page.getByRole('radio', { name: 'Typing test' }).click()
  await page.locator('#pg-vol').fill('80')
  await page.locator('#pg-room').fill('25')
  await page.screenshot({ path: info.outputPath('playground-desktop.png'), fullPage: true })

  // PlaygroundMobile: a tap on the smaller board plays too.
  await page.setViewportSize({ width: 390, height: 844 })
  await expect(page.getByRole('heading', { name: 'PLAYGROUND' })).toBeVisible()
  await playOne(page, async () => {
    const phoneBoard = page.getByTestId('keyboard').last()
    await phoneBoard.getByRole('button', { name: 'W', exact: true }).hover()
    await page.mouse.down()
    await page.mouse.up()
  })
  await page.getByRole('button', { name: /Tap for the next pad/ }).click()
  await page.screenshot({ path: info.outputPath('playground-mobile.png'), fullPage: true })
})

test("someone else's public build plays; their private build is not found", async ({ page }) => {
  const { recipes } = await listen(page)
  await signIn(page, member)
  await page.goto(`/keylab/playground?build=${theirsPublic.id}`)
  await expect(page.getByTestId('playground-build')).toContainText(`${token} THEIRS`.toUpperCase())
  // No pad saved with it: the design's sky.
  await expect(page.getByTestId('desk-pad')).toHaveAttribute('data-pad', 'sky')
  await expect.poll(() => recipes.length).toBe(1)
  await expect(page.getByText('Loading the sound…')).toHaveCount(0)
  await playOne(page, async () => {
    await page.keyboard.down('KeyA')
    await page.keyboard.up('KeyA')
  })

  await page.goto(`/keylab/playground?build=${theirsPrivate.id}`)
  await expect(page.getByRole('heading', { name: 'Build not found' })).toBeVisible()
  await expect(page.getByText(`${token} Hidden`)).toHaveCount(0)
})

test('without an id the playground plays the build being made, or asks for a switch', async ({ page }) => {
  await listen(page)
  await page.addInitScript((slug) => {
    if (!window.sessionStorage.getItem('e2e-pg')) {
      window.sessionStorage.setItem('e2e-pg', '1')
      window.localStorage.setItem('keylab.build', JSON.stringify({ switch: slug, mods: { 'case-foam': 1 } }))
    }
  }, sw.slug)
  await page.goto('/keylab/playground')
  await expect(page.getByTestId('playground-build')).toContainText(`${token} MILK 65 · ${token} MILK · CASE FOAM`.toUpperCase())
  await expect(page.getByText('Loading the sound…')).toHaveCount(0)
  await playOne(page, async () => {
    await page.keyboard.down('KeyS')
    await page.keyboard.up('KeyS')
  })
  await expect(page.getByTestId('desk-pad')).toHaveAttribute('data-pad', 'sky')

  // A pad picked on a builder page is kept with the build, so the playground starts on it.
  await page.setViewportSize({ width: 1440, height: 1000 })
  await page.goto(`/keylab/mods?switch=${sw.slug}`)
  await page.getByRole('button', { name: /^Desk pad: Sky$/ }).click()
  await page.getByRole('radio', { name: 'Stripes' }).click()
  expect(await page.evaluate(() => JSON.parse(window.localStorage.getItem('keylab.build') ?? '{}').deskPad)).toBe('stripes')
  await page.goto('/keylab/keycaps')
  await expect(page.getByRole('button', { name: /^Desk pad: Stripes$/ })).toBeVisible()
  await page.goto('/keylab/playground')
  await expect(page.getByTestId('desk-pad')).toHaveAttribute('data-pad', 'stripes')

  await page.evaluate(() => window.localStorage.removeItem('keylab.build'))
  await page.reload()
  await expect(page.getByRole('heading', { name: 'Pick a switch first' })).toBeVisible()
  await expect(page.getByRole('link', { name: 'Pick a switch' })).toHaveAttribute('href', '/keylab/switches')
})
