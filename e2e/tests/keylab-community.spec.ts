import { randomUUID } from 'node:crypto'
import { expect, test, type Page } from '@playwright/test'
import { createUser, deleteUser, newUser, signIn } from './support'
import { createDraft, markOnboarded, markStockSoundsReady, setPublished, xsrf } from './keylab-support'

// KL3 community stories, end to end against the local stack: a visitor opens
// another member's public profile and tries their setup (US-19), follows them
// (US-18), likes a build and finds it in Liked (US-21), collects it (US-22),
// copies it into the builder (US-15), reports and blocks them, then unblocks
// in Settings (US-23). The gallery's API answers guests with authors (US-20).
const author = newUser('keylab-author')
const visitor = newUser('keylab-visitor')
const API = '/bff/keylab/v1'
const token = `Cm${Date.now().toString(36)}`
let sw = { id: '', slug: '', name: '' }
let build = { id: '' }
let authorName = ''

async function save(page: Page, name: string): Promise<{ id: string }> {
  const res = await page.request.post(`${API}/builds`, {
    data: {
      name,
      visibility: 'public',
      layout: '65',
      switch: { slug: sw.slug },
      mods: [{ slug: 'lube', level: 'light' }],
      keycaps: { set: 'navy-sun' },
      case: { material: 'alu', color: '#2B4677', plate: 'brass', mount: 'gasket' },
    },
    headers: { 'Idempotency-Key': randomUUID(), 'X-XSRF-TOKEN': await xsrf(page) },
  })
  expect(res.status()).toBe(201)
  return res.json()
}

test.beforeAll(async ({ browser }) => {
  // The author is also an editor, only to publish the switch the build uses.
  await createUser(author, ['keylab-editor'])
  await createUser(visitor)
  const page = await browser.newPage()
  await signIn(page, author)
  await markOnboarded(page)
  sw = await createDraft(page, { name: `${token} Milk`, type: 'linear', profile: 'deep', forceG: 50 })
  markStockSoundsReady(sw.id, token.toLowerCase())
  expect(await setPublished(page, sw.id, true)).toBe(200)
  build = await save(page, `${token} Night Thock`)
  // ME-02: pin it as the daily driver, so the public profile shows Try their setup.
  const me = await page.request.get(`${API}/me`)
  authorName = (await me.json()).username
  const pinned = await page.request.patch(`${API}/me/profile`, {
    data: { dailyDriverBuildId: build.id },
    headers: { 'Content-Type': 'application/merge-patch+json', 'If-Match': me.headers()['etag'], 'X-XSRF-TOKEN': await xsrf(page) },
  })
  expect(pinned.status()).toBe(200)
  await page.close()
})

test.afterAll(async ({ browser }) => {
  const page = await browser.newPage()
  await signIn(page, author)
  if (sw.id) await setPublished(page, sw.id, false)
  await page.close()
  for (const u of [author, visitor]) await deleteUser(u.email)
})

test('a guest gets the gallery with authors, and the landing page draws it', async ({ page }, info) => {
  const res = await page.request.get(`${API}/community/builds?filter=new&page_size=50`)
  expect(res.status()).toBe(200)
  const mine = (await res.json()).data.find((b: { id: string }) => b.id === build.id)
  expect(mine.owner.username).toBe(authorName)
  expect((await page.request.get(`${API}/community/builds?filter=odd`)).status()).toBe(400)

  await page.setViewportSize({ width: 1440, height: 1100 })
  await page.goto('/keylab/home')
  await expect(page.getByRole('heading', { name: 'Built by the community' })).toBeVisible()
  await page.getByRole('heading', { name: 'Built by the community' }).scrollIntoViewIfNeeded()
  await page.screenshot({ path: info.outputPath('gallery.png') })
})

test("a visitor tries, follows, likes, collects and copies another member's build", async ({ page }, info) => {
  await signIn(page, visitor)
  await markOnboarded(page)
  await page.setViewportSize({ width: 1440, height: 1100 })
  await page.goto(`/keylab/u/${authorName}`)
  await expect(page.getByTestId('try-setup')).toHaveAttribute('href', `/keylab/playground?build=${build.id}`)
  await expect(page.getByTestId('try-setup-head')).toHaveAttribute('href', `/keylab/playground?build=${build.id}`)
  await expect(page.getByRole('button', { name: 'Open in builder' })).toHaveCount(0)

  // US-18: Follow, then Following.
  await page.getByRole('button', { name: 'Follow', exact: true }).click()
  await expect(page.getByRole('button', { name: 'Following', exact: true })).toBeVisible()
  await page.screenshot({ path: info.outputPath('public-profile.png'), fullPage: true })

  // US-22: Collect the build into a new collection from its card.
  const card = page.locator('article, li, div').filter({ has: page.getByTestId('collect') }).filter({ hasText: `${token} Night Thock` }).last()
  await card.getByTestId('collect').click()
  const dialog = page.getByTestId('collect-dialog')
  await expect(dialog.getByRole('heading', { name: 'Add to a collection' })).toBeVisible()
  await dialog.getByLabel('New collection name').fill(`${token} Office quiet`)
  await dialog.getByRole('button', { name: 'Create' }).click()
  await expect(dialog.getByRole('checkbox', { name: new RegExp(`${token} Office quiet`) })).toBeChecked()
  await page.screenshot({ path: info.outputPath('collect-dialog.png') })
  await dialog.getByRole('button', { name: 'Close' }).last().click()

  // US-21: like it (SOC-09), then it is in my Liked tab with its author.
  const liked = await page.request.put(`${API}/me/likes/${build.id}`, { headers: { 'X-XSRF-TOKEN': await xsrf(page) } })
  expect(liked.status()).toBe(204)
  await page.goto('/keylab/profile')
  await page.getByRole('tab', { name: /Liked/ }).click()
  await expect(page.getByText(`${token} Night Thock`)).toBeVisible()
  await expect(page.getByTestId('build-author').first()).toHaveAttribute('href', `/keylab/u/${authorName}`)
  await page.screenshot({ path: info.outputPath('my-liked.png'), fullPage: true })
  await page.getByRole('tab', { name: /Collections/ }).click()
  await expect(page.getByRole('heading', { name: `${token} Office quiet` })).toBeVisible()
  await page.screenshot({ path: info.outputPath('my-collections.png'), fullPage: true })

  // US-15: Copy to my builds opens the copy in the builder.
  await page.goto(`/keylab/u/${authorName}`)
  const copying = page.waitForResponse((r) => r.url().endsWith(`/builds/${build.id}/copies`))
  await page.getByTestId('copy-build').first().click()
  expect((await copying).status()).toBe(201)
  await expect(page).toHaveURL(/\/keylab\/?$/)
})

test('a visitor reports and blocks a member, then unblocks them in Settings', async ({ page }, info) => {
  await signIn(page, visitor)
  await markOnboarded(page)
  await page.setViewportSize({ width: 1440, height: 1100 })
  await page.goto(`/keylab/u/${authorName}`)

  await page.getByTestId('profile-menu').click()
  await page.getByRole('menuitem', { name: `Report @${authorName}` }).click()
  const report = page.getByTestId('report-dialog')
  await report.getByLabel('Spam').check()
  await page.screenshot({ path: info.outputPath('report-dialog.png') })
  await report.getByRole('button', { name: 'Send report' }).click()
  await expect(page.getByText('Thanks for the report')).toBeVisible()

  await page.getByTestId('profile-menu').click()
  await page.getByTestId('block').click()
  await expect(page.getByText(`Blocked @${authorName}`)).toBeVisible()
  await expect(page.getByRole('button', { name: /^Follow/ })).toHaveCount(0)
  await page.screenshot({ path: info.outputPath('blocked.png') })

  await page.goto('/keylab/settings')
  await expect(page.getByTestId('blocked-count')).toHaveText('1 blocked')
  await page.getByTestId('manage-blocked').click()
  await expect(page.getByTestId('blocked-dialog')).toContainText(`@${authorName}`)
  await page.screenshot({ path: info.outputPath('settings-blocked.png') })
  await page.getByTestId('unblock').click()
  await expect(page.getByText(`Unblocked @${authorName}`)).toBeVisible()
  await expect(page.getByTestId('blocked-dialog')).toContainText('You haven’t blocked anyone.')
})
