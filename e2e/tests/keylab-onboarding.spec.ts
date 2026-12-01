import { expect, test } from '@playwright/test'
import { createUser, deleteUser, newUser, signIn } from './support'
import { createDraft, markStockSoundsReady, setPublished } from './keylab-support'

// US-01, end to end: a new member opening KeyLab gets three questions, each
// skippable; the answers go to ME-06; the last step opens the builder on the
// chosen layout with a switch of the chosen sound; and it shows once.
const member = newUser('keylab-onboard')
const skipper = newUser('keylab-onboard-skip')
const editor = newUser('keylab-onboard-editor')
const token = `On${Date.now().toString(36)}`
const SOUNDS = '/bff/keylab/v1/assets/sounds/e2e-onboard/'
const API = '/bff/keylab/v1'
let sw = { id: '', slug: '', name: '' }

test.beforeAll(async ({ browser }) => {
  await createUser(editor, ['keylab-editor'])
  await createUser(member)
  await createUser(skipper)
  // At least one recorded clacky switch, so "a matching switch" always exists.
  const page = await browser.newPage()
  await signIn(page, editor)
  sw = await createDraft(page, { name: `${token} Clack`, type: 'clicky', profile: 'clacky', forceG: 60 })
  markStockSoundsReady(sw.id, token.toLowerCase(), SOUNDS)
  expect(await setPublished(page, sw.id, true)).toBe(200)
  await page.close()
})

test.afterAll(async ({ browser }) => {
  const page = await browser.newPage()
  await signIn(page, editor)
  if (sw.id) await setPublished(page, sw.id, false)
  await page.close()
  for (const u of [member, skipper, editor]) await deleteUser(u.email)
})

test('three skippable questions, then the builder on the chosen layout with a matching switch, once', async ({ page }, info) => {
  await signIn(page, member)
  await page.setViewportSize({ width: 1440, height: 1000 })
  await page.goto('/keylab')
  await expect(page).toHaveURL(/\/keylab\/onboarding$/)
  await expect(page.getByRole('heading', { name: 'HOW MUCH HAVE YOU BUILT BEFORE?' })).toBeVisible()
  await expect(page.getByText('Step 1 of 3').filter({ visible: true })).toBeVisible()
  const next = page.getByRole('button', { name: 'Continue →' })
  await expect(next).toHaveAttribute('aria-disabled', 'true')
  await page.getByRole('radio', { name: /Built one before/ }).click()
  await expect(next).toHaveAttribute('aria-disabled', 'false')
  await page.screenshot({ path: info.outputPath('onboarding-step1.png') })
  // Changed my mind: skipping the question drops the pick.
  await page.getByTestId('onboarding-skip-question').click()

  await expect(page.getByRole('heading', { name: 'WHICH SOUND DO YOU LIKE?' })).toBeVisible()
  await page.getByRole('radio', { name: /Clacky/ }).click()
  await expect(page.getByRole('radio', { name: /Clacky/ })).toHaveAttribute('aria-checked', 'true')
  await page.screenshot({ path: info.outputPath('onboarding-step2.png') })
  await next.click()

  await expect(page.getByRole('heading', { name: 'PICK A STARTING LAYOUT.' })).toBeVisible()
  await expect(page.getByRole('radio', { name: /65%/ })).toHaveAttribute('aria-checked', 'true')
  await page.getByRole('radio', { name: /TKL/ }).click()
  await expect(page.getByTestId('keyboard')).toHaveAttribute('data-layout', 'tkl')
  await expect(page.getByTestId('onboarding-summary')).toHaveText('TKL · CLACKY SOUND · NEW TO THIS')
  await page.screenshot({ path: info.outputPath('onboarding-step3.png') })

  const saved = page.waitForRequest((r) => r.method() === 'PUT' && new URL(r.url()).pathname === `${API}/me/onboarding`)
  await page.getByTestId('onboarding-open').click()
  expect((await saved).postDataJSON()).toEqual({ experience: null, soundProfile: 'clacky', layout: 'tkl' })

  // The builder: the chosen layout, and the switch is a clacky one.
  await expect(page).toHaveURL(/\/keylab\/mods\?switch=/)
  const slug = new URL(page.url()).searchParams.get('switch')!
  const chosen = await (await page.request.get(`${API}/switches/${slug}`)).json()
  expect(chosen.profile).toBe('clacky')
  await expect(page.getByTestId('keyboard').first()).toHaveAttribute('data-layout', 'tkl')
  const build = JSON.parse((await page.evaluate(() => window.localStorage.getItem('keylab.build'))) ?? '{}')
  expect(build).toMatchObject({ layout: 'tkl', switch: slug })
  await page.screenshot({ path: info.outputPath('onboarding-builder.png') })

  const answers = await (await page.request.get(`${API}/me/onboarding`)).json()
  expect(answers).toMatchObject({ soundProfile: 'clacky', layout: 'tkl' })
  expect(answers.experience ?? null).toBeNull()
  expect(answers.answeredAt).toBeTruthy()

  // Once per account: the builder's home stays the builder.
  await page.goto('/keylab')
  await expect(page.getByRole('heading', { name: 'Start a build' })).toBeVisible()
  await expect(page).toHaveURL(/\/keylab$/)
})

test('on a phone, Skip leaves onboarding for good', async ({ page }, info) => {
  await signIn(page, skipper)
  await page.setViewportSize({ width: 390, height: 844 })
  await page.goto('/keylab')
  await expect(page).toHaveURL(/\/keylab\/onboarding$/)
  await expect(page.getByRole('radio', { name: /I build a lot/ })).toContainText('Skip the tips. Give me force curves.')
  await page.screenshot({ path: info.outputPath('onboarding-phone.png') })
  await page.getByTestId('onboarding-skip').click()
  await expect(page).toHaveURL(/\/keylab$/)
  const answers = await (await page.request.get(`${API}/me/onboarding`)).json()
  expect(answers.answeredAt).toBeTruthy()
  await page.goto('/keylab')
  await expect(page.getByRole('heading', { name: 'Start a build' })).toBeVisible()
  await expect(page).toHaveURL(/\/keylab$/)
})
