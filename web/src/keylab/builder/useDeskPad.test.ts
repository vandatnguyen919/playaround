import { test } from 'node:test'
import assert from 'node:assert/strict'
import { padIndex } from './useDeskPad.ts'

test('a pad id finds its place in PADS; none or an unknown one is Sky', () => {
  assert.equal(padIndex('sky'), 0)
  assert.equal(padIndex('walnut'), 6)
  assert.equal(padIndex(undefined), 0)
  assert.equal(padIndex('lava'), 0)
})
