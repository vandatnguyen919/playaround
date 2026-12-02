import assert from 'node:assert/strict'
import { test } from 'node:test'
import type { Build } from '../api/builds.ts'
import { toggledLike } from './likes.ts'

test('liking adds one, unliking takes it back, never below zero', () => {
  const b = { id: 'x', likeCount: 2, liked: false } as Build
  const on = toggledLike(b)
  assert.equal(on.liked, true)
  assert.equal(on.likeCount, 3)
  const off = toggledLike(on)
  assert.equal(off.liked, false)
  assert.equal(off.likeCount, 2)
  assert.equal(toggledLike({ id: 'y', likeCount: 0, liked: true } as Build).likeCount, 0)
})
