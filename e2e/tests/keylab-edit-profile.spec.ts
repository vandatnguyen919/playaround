import { expect, test } from '@playwright/test'
import { createUser, deleteUser, newUser, signIn } from './support'

// US-24, end to end: a member edits name, username (checked while typing),
// bio, location and links; a taken username and bad fields are named next to
// the field; Save returns to My profile with the saved toast.
const member = newUser('keylab-profile')
const rival = newUser('keylab-profile-rival')
const API = '/bff/keylab/v1'
const stamp = Date.now().toString(36)
let rivalName = ''

test.beforeAll(async ({ browser }) => {
  await createUser(member)
  await createUser(rival)
  // The rival's first read makes their profile, so their username is taken.
  const page = await browser.newPage()
  await signIn(page, rival)
  rivalName = (await (await page.request.get(`${API}/me`)).json()).username
  await page.close()
})

test.afterAll(async () => {
  for (const u of [member, rival]) await deleteUser(u.email)
})

test('edit name, username, bio, location and links, then land on My profile with the toast', async ({ page }, info) => {
  await signIn(page, member)
  await page.setViewportSize({ width: 1440, height: 1100 })
  await page.goto('/keylab/profile')
  await page.getByRole('link', { name: 'Edit profile' }).click()
  await expect(page).toHaveURL(/\/keylab\/profile\/edit$/)
  await expect(page.getByRole('heading', { name: 'Edit profile' })).toBeVisible()
  await expect(page.getByText('This is your current username.')).toBeVisible()
  await expect(page.getByText('No changes yet')).toBeVisible()

  // Live check: a taken username says so before Save.
  const user = page.getByLabel('Username', { exact: true })
  await user.fill(rivalName)
  await expect(page.getByText(`@${rivalName} is taken. Try another.`)).toBeVisible()
  await expect(user).toHaveAttribute('aria-invalid', 'true')

  const mine = `e2e.${stamp}`.slice(0, 20)
  await user.fill(mine)
  await expect(page.getByText(`✓ @${mine} is available.`)).toBeVisible()

  // Bad fields are named next to the field and in the summary.
  await page.getByLabel('Website', { exact: true }).fill('keylab.example')
  await page.getByLabel('Display name', { exact: true }).fill('')
  await page.getByRole('button', { name: 'Save changes' }).click()
  await expect(page.getByRole('alert').filter({ hasText: 'Fix 2 fields to save: display name, website.' })).toBeVisible()
  await expect(page.getByText('Start with https:// and include a domain, like https://you.example.')).toBeVisible()
  await expect(page.getByText('Add a display name.')).toBeVisible()
  await page.screenshot({ path: info.outputPath('edit-profile-errors.png'), fullPage: true })

  await page.getByLabel('Display name', { exact: true }).fill('Thock Tester')
  await page.getByLabel('Bio', { exact: true }).fill('Linears, foam, no rattle.')
  await page.getByLabel('Location', { exact: true }).fill('Hanoi, Vietnam')
  await page.getByLabel('Website', { exact: true }).fill('https://thock.example')
  await page.getByLabel('YouTube', { exact: true }).fill('@thocktester')
  await expect(page.getByText('Unsaved changes')).toBeVisible()
  // The preview follows the form.
  const preview = page.locator('.ep-preview')
  await expect(preview.getByRole('heading', { name: 'Thock Tester' })).toBeVisible()
  await expect(preview.getByText(`@${mine}`)).toBeVisible()
  await page.screenshot({ path: info.outputPath('edit-profile-desktop.png'), fullPage: true })

  const saved = page.waitForRequest((r) => r.method() === 'PATCH' && new URL(r.url()).pathname === `${API}/me/profile`)
  await page.getByRole('button', { name: 'Save changes' }).click()
  const request = await saved
  expect(request.headers()['if-match']).toBe('"0"')
  expect(request.postDataJSON()).toEqual({
    displayName: 'Thock Tester',
    username: mine,
    bio: 'Linears, foam, no rattle.',
    location: 'Hanoi, Vietnam',
    links: { website: 'https://thock.example', youtube: 'thocktester' },
  })

  await expect(page).toHaveURL(/\/keylab\/profile$/)
  await expect(page.getByRole('status').filter({ hasText: 'Profile saved' })).toBeVisible()
  await expect(page.getByText('Your changes are live on your profile.')).toBeVisible()
  await expect(page.getByRole('heading', { level: 1, name: 'Thock Tester' })).toBeVisible()
  await expect(page.getByText(`@${mine}`)).toBeVisible()
  await expect(page.getByText('Hanoi, Vietnam')).toBeVisible()
  await page.screenshot({ path: info.outputPath('my-profile-saved.png') })

  const me = await (await page.request.get(`${API}/me`)).json()
  expect(me).toMatchObject({ username: mine, displayName: 'Thock Tester', links: { youtube: 'thocktester' } })

  // The toast shows once.
  await page.reload()
  await expect(page.getByRole('heading', { level: 1, name: 'Thock Tester' })).toBeVisible()
  await expect(page.getByText('Profile saved')).toHaveCount(0)
})

test('on a phone, the form is one column with the save bar above the tab bar', async ({ page }, info) => {
  await signIn(page, member)
  await page.setViewportSize({ width: 390, height: 844 })
  await page.goto('/keylab/profile/edit')
  await expect(page.getByRole('link', { name: 'Back to profile' }).filter({ visible: true })).toBeVisible()
  await expect(page.locator('.ep-preview')).toBeHidden()
  await expect(page.getByRole('button', { name: 'Save changes' })).toBeInViewport()
  await page.screenshot({ path: info.outputPath('edit-profile-phone.png') })
})
