import assert from 'node:assert/strict'
import { test } from 'node:test'
import { collectionTag, itemOf } from './collections.ts'
import type { Collection } from './people.ts'

const c = {
  id: 'c1',
  name: 'Office quiet',
  visibility: 'private',
  version: 3,
  items: [
    { id: 'i1', kind: 'build', build: { id: 'b1' } },
    { id: 'i2', kind: 'switch', switch: { slug: 'milk-yellow' } },
  ],
} as unknown as Collection

test('finds the item for a build or a switch', () => {
  assert.equal(itemOf(c, { kind: 'build', id: 'b1' }), 'i1')
  assert.equal(itemOf(c, { kind: 'switch', slug: 'milk-yellow' }), 'i2')
  assert.equal(itemOf(c, { kind: 'build', id: 'nope' }), null)
})

test('the If-Match tag is the quoted version', () => {
  assert.equal(collectionTag(c), '"3"')
})
