import { expect, test } from '@playwright/test'
import { APP, createUser, deleteUser, expectLoginPage, fillLogin, newUser, signIn } from './support'
import { createDraft, markStockSoundsReady, setPublished } from './keylab-support'

// US-13, end to end: a guest's Save build keeps the build in this browser and
// opens sign-in; the first KeyLab page after sign-in sends the kept builds to
// BLD-09, all private, and clears the browser's copies only once they are saved.
const member = newUser('keylab-guest')
const editor = newUser('keylab-guest-editor')
const token = `Gi${Date.now().toString(36)}`
const SOUNDS = '/bff/keylab/v1/assets/sounds/e2e-guest/'
const API = '/bff/keylab/v1'
const GUEST_KEY = 'keylab.guestBuilds'
let sw = { id: '', slug: '', name: '' }

test.beforeAll(async ({ browser }) => {
  await createUser(editor, ['keylab-editor'])
  await createUser(member)
  const page = await browser.newPage()
  await signIn(page, editor)
  sw = await createDraft(page, { name: `${token} Oat`, type: 'linear', profile: 'deep', forceG: 50 })
  markStockSoundsReady(sw.id, token.toLowerCase(), SOUNDS)
  expect(await setPublished(page, sw.id, true)).toBe(200)
  await page.close()
})

test.afterAll(async ({ browser }) => {
  const page = await browser.newPage()
  await signIn(page, editor)
  if (sw.id) await setPublished(page, sw.id, false)
  await page.close()
  await deleteUser(member.email)
  await deleteUser(editor.email)
})

test('a guest build waits in the browser, is saved private after sign-in, then the copy is cleared', async ({ page }, info) => {
  await page.addInitScript((slug) => {
    if (!window.sessionStorage.getItem('e2e-guest')) {
      window.sessionStorage.setItem('e2e-guest', '1')
      window.localStorage.setItem('keylab.build', JSON.stringify({ switch: slug, keycapSet: 'navy-sun' }))
    }
  }, sw.slug)
  await page.setViewportSize({ width: 1440, height: 1200 })

  // A guest: Save build keeps it here and opens sign-in.
  await page.goto(`/keylab/keycaps?switch=${sw.slug}`)
  await expect(page.getByText('Sign in to keep it. It waits in this browser until you do.').first()).toBeVisible()
  await page.screenshot({ path: info.outputPath('guest-save.png') })
  await page.getByTestId('save-build').first().click()
  await expectLoginPage(page)

  await fillLogin(page, member.email, member.password)
  await expect(page).toHaveURL(`${APP}/`)
  const kept = JSON.parse((await page.evaluate((key) => window.localStorage.getItem(key), GUEST_KEY)) ?? 'null')
  expect(kept.builds).toHaveLength(1)
  expect(kept.builds[0]).toMatchObject({ name: `${sw.name} 65`, visibility: 'private' })
  expect(kept.key).toMatch(/^[0-9a-f-]{36}$/)

  // The first KeyLab page signed in imports it (BLD-09) and opens My builds on it.
  const imports: (string | null)[] = []
  page.on('request', (r) => {
    if (r.method() === 'POST' && new URL(r.url()).pathname === `${API}/me/builds/imports`) imports.push(r.headers()['idempotency-key'] ?? null)
  })
  await page.goto('/keylab')
  await expect(page).toHaveURL(/\/keylab\/builds$/)
  await expect(page.getByTestId('builds-status')).toHaveText(`${sw.name} 65 saved`)
  await expect(page.getByLabel('Build name')).toHaveValue(`${sw.name} 65`)
  expect(imports).toEqual([kept.key])

  const mine = (await (await page.request.get(`${API}/me/builds`)).json()).data
  expect(mine).toHaveLength(1)
  expect(mine[0]).toMatchObject({ name: `${sw.name} 65`, visibility: 'private' })
  expect(await page.evaluate((key) => window.localStorage.getItem(key), GUEST_KEY)).toBeNull()
  await expect(page.getByTestId('current-build')).toContainText(`${sw.name} 65`)
  await page.screenshot({ path: info.outputPath('guest-imported.png'), fullPage: true })

  // Nothing left to import: another visit saves nothing new, and onboarding (US-01) comes next.
  await page.goto('/keylab')
  await expect(page).toHaveURL(/\/keylab\/onboarding$/)
  expect(imports).toHaveLength(1)
})

test('a failed import keeps the copies for the next visit', async ({ page }) => {
  await signIn(page, member)
  await page.evaluate(({ key, slug }) => {
    window.localStorage.setItem(key, JSON.stringify({ key: crypto.randomUUID(), builds: [{ name: 'Gone', layout: '65', switch: { slug: `${slug}-gone` }, visibility: 'private' }] }))
  }, { key: GUEST_KEY, slug: sw.slug })
  const answered = page.waitForResponse((r) => new URL(r.url()).pathname === `${API}/me/builds/imports`)
  await page.goto('/keylab')
  expect((await answered).status()).toBe(422)
  await expect(page).toHaveURL(/\/keylab$/)
  expect(await page.evaluate((key) => window.localStorage.getItem(key), GUEST_KEY)).not.toBeNull()
  await page.evaluate((key) => window.localStorage.removeItem(key), GUEST_KEY)
})
