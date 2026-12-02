import { test } from 'node:test'
import assert from 'node:assert/strict'
import { badgeViews, layoutWord, meterTicks, monthYear, positionOf, statTiles, TICKS } from './profileView.ts'

test('stat tiles show real counts and a dash where the API has no count yet', () => {
  const tiles = statTiles({ builds: 4, likesReceived: 1200 })
  assert.deepEqual(
    tiles.map((t) => [t.label, t.value]),
    [
      ['Builds', '4'],
      ['Likes received', '1,200'],
      ['Followers', '—'],
      ['Following', '—'],
      ['Switches tried', '—'],
    ],
  )
})

test('the meter marks the position in coral, ink before it', () => {
  const ticks = meterTicks(37)
  assert.equal(ticks.length, TICKS)
  const on = ticks.findIndex((t) => t.color === '#F16B53')
  assert.equal(on, 10)
  assert.equal(ticks[on].height, 30)
  assert.ok(ticks.slice(0, on).every((t) => t.color === '#2C2A5A'))
  assert.ok(ticks.slice(on + 1).every((t) => t.color === '#FFFFFF'))
  assert.equal(positionOf({ profile: 'poppy' }), 63)
})

test('badges: the owner sees all four, earned or not; a visitor sees only earned ones', () => {
  const earned = [{ slug: 'first-build', name: 'First build', earnedAt: '2026-03-04T10:00:00Z' }]
  const own = badgeViews(earned, true)
  assert.deepEqual(
    own.map((b) => [b.kind, b.earned, b.date]),
    [
      ['first-build', true, 'MAR 2026'],
      ['tried-25', false, ''],
      ['mod-master', false, ''],
      ['featured', false, ''],
    ],
  )
  assert.deepEqual(
    badgeViews(earned, false).map((b) => b.kind),
    ['first-build'],
  )
  assert.equal(monthYear(undefined), '')
})

test('layouts read as the design writes them', () => {
  assert.equal(layoutWord('65'), '65%')
  assert.equal(layoutWord('tkl'), 'TKL')
  assert.equal(layoutWord('full'), '100%')
  assert.equal(layoutWord(undefined), '—')
})
