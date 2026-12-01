import assert from 'node:assert/strict'
import { test } from 'node:test'
import {
  cleanInput,
  errorSummary,
  fieldErrors,
  formOf,
  initialsOf,
  joinedLabel,
  patchOf,
  pinsOf,
  pinsPatchOf,
  type ProfileForm,
} from './profileForm.ts'

const saved: ProfileForm = formOf({
  displayName: 'Thockwise',
  username: 'thockwise',
  bio: 'Chasing the perfect thock.',
  location: '',
  links: { youtube: 'thockwise' },
})

test('a clean form has no errors', () => {
  assert.deepEqual(fieldErrors(saved), {})
})

test('each rule has the design message', () => {
  const errors = fieldErrors({
    ...saved,
    name: '  ',
    user: 'No',
    web: 'keylab.example',
    yt: '@me',
    ig: 'a b',
    dc: 'D',
  })
  assert.equal(errors.name, 'Add a display name.')
  assert.equal(errors.user, '3–20 characters: lowercase letters, numbers, dots or underscores.')
  assert.equal(errors.web, 'Start with https:// and include a domain, like https://you.example.')
  assert.equal(errors.yt, 'Use only your handle, without spaces or the @.')
  assert.equal(errors.ig, 'Use letters, numbers, dots and underscores.')
  assert.equal(errors.dc, '2–32 lowercase letters, numbers, dots or underscores.')
  assert.equal(fieldErrors({ ...saved, user: '' }).user, 'Pick a username.')
  assert.equal(
    errorSummary({ user: 'x', web: 'y' }),
    'Fix 2 fields to save: username, website.',
  )
  assert.equal(errorSummary({ name: 'x' }), 'Fix 1 field to save: display name.')
})

test('lengths count characters, not UTF-16 units', () => {
  assert.deepEqual(fieldErrors({ ...saved, bio: '🎹'.repeat(160) }), {})
  assert.equal(fieldErrors({ ...saved, bio: '🎹'.repeat(161) }).bio, 'Use 160 characters or fewer.')
  assert.equal(cleanInput('bio', '🎹'.repeat(170)), '🎹'.repeat(160))
})

test('inputs are cleaned as the design cleans them', () => {
  assert.equal(cleanInput('user', ' @Thock.Wise '), 'thock.wise')
  assert.equal(cleanInput('ig', '@clack'), 'clack')
  assert.equal(cleanInput('name', ' Keeps spaces '), ' Keeps spaces ')
})

test('the patch holds only what changed, an emptied link as null', () => {
  assert.deepEqual(patchOf(saved, saved), {})
  assert.deepEqual(
    patchOf(saved, { ...saved, name: ' Thock Wise ', yt: '', web: 'https://t.example' }),
    { displayName: 'Thock Wise', links: { youtube: null, website: 'https://t.example' } },
  )
})

test('initials and joined date', () => {
  assert.equal(initialsOf('Thock Wise Extra'), 'TW')
  assert.equal(initialsOf('thockwise'), 'T')
  assert.equal(initialsOf('  '), '?')
  assert.equal(joinedLabel('2026-03-04T10:00:00Z'), 'Joined Mar 2026')
  assert.equal(joinedLabel(undefined), '')
})

test('pinsPatchOf sends only the changed pin and tabs', () => {
  const saved = pinsOf({ dailyDriver: { id: 'a' }, publicTabs: { activity: false } })
  assert.deepEqual(saved, {
    dailyDriver: 'a',
    tabs: { builds: true, liked: true, collections: true, activity: false },
    avatarColor: '#FFD24D',
  })
  assert.deepEqual(pinsPatchOf(saved, saved), {})
  assert.deepEqual(pinsPatchOf(saved, { ...saved, dailyDriver: null, tabs: { ...saved.tabs, liked: false }, avatarColor: '#C6F079' }), {
    dailyDriverBuildId: null,
    publicTabs: { liked: false },
    avatarColor: '#C6F079',
  })
})
