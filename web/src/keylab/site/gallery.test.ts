import assert from 'node:assert/strict'
import { test } from 'node:test'
import type { Build } from '../api/builds.ts'
import { galleryOf } from './gallery.ts'

const b = (id: string) => ({ id }) as Build

test('featured come first in slot order, then popular without repeats, up to the size', () => {
  const out = galleryOf([b('f1'), b('f2')], [b('p1'), b('f1'), b('p2'), b('p3'), b('p4'), b('p5')], 5)
  assert.deepEqual(out.map((x) => x.id), ['f1', 'f2', 'p1', 'p2', 'p3'])
})

test('no featured builds still fills from popular', () => {
  assert.deepEqual(galleryOf([], [b('p1')], 6).map((x) => x.id), ['p1'])
})
