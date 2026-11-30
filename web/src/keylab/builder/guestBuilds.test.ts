import { test } from 'node:test'
import assert from 'node:assert/strict'
import type { BuildInput } from '../api/builds.ts'
import { clearGuestBuilds, GUEST_KEY, keepGuestBuild, loadGuestBuilds } from './guestBuilds.ts'

function memory() {
  const items = new Map<string, string>()
  return {
    getItem: (k: string) => items.get(k) ?? null,
    setItem: (k: string, v: string) => void items.set(k, v),
    removeItem: (k: string) => void items.delete(k),
  }
}

function build(name: string, switchId: string): BuildInput {
  return { name, layout: '65', switchId, visibility: 'public' } as BuildInput
}

let n = 0
const key = () => `key-${++n}`

test('a kept build is private and has a new import key each time', () => {
  const storage = memory()
  assert.equal(keepGuestBuild(build('Night', 'sw-1'), storage, key), 1)
  const first = loadGuestBuilds(storage)
  assert.equal(first?.builds[0].visibility, 'private')
  keepGuestBuild(build('Day', 'sw-2'), storage, key)
  const second = loadGuestBuilds(storage)
  assert.notEqual(second?.key, first?.key)
  assert.deepEqual(second?.builds.map((b) => b.name), ['Night', 'Day'])
})

test('the same parts again replace the earlier copy, and only the last 3 are kept', () => {
  const storage = memory()
  keepGuestBuild(build('A', 'sw-1'), storage, key)
  keepGuestBuild(build('B', 'sw-2'), storage, key)
  keepGuestBuild(build('A again', 'sw-1'), storage, key)
  assert.deepEqual(loadGuestBuilds(storage)?.builds.map((b) => b.name), ['B', 'A again'])
  keepGuestBuild(build('C', 'sw-3'), storage, key)
  assert.equal(keepGuestBuild(build('D', 'sw-4'), storage, key), 3)
  assert.deepEqual(loadGuestBuilds(storage)?.builds.map((b) => b.name), ['A again', 'C', 'D'])
})

test('nothing, broken JSON or an empty list read as nothing kept; clear removes them', () => {
  const storage = memory()
  assert.equal(loadGuestBuilds(storage), null)
  storage.setItem(GUEST_KEY, '{oops')
  assert.equal(loadGuestBuilds(storage), null)
  storage.setItem(GUEST_KEY, JSON.stringify({ key: 'k', builds: [] }))
  assert.equal(loadGuestBuilds(storage), null)
  keepGuestBuild(build('A', 'sw-1'), storage, key)
  clearGuestBuilds(storage)
  assert.equal(loadGuestBuilds(storage), null)
  assert.equal(loadGuestBuilds(null), null)
})
