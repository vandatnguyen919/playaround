import assert from 'node:assert/strict'
import { test } from 'node:test'
import { clampView, cropOf, maxZoom } from './avatarCrop.ts'

test('at 100 % the shorter side fills the frame, centred', () => {
  assert.deepEqual(cropOf({ width: 800, height: 600 }, { zoom: 100, ox: 0, oy: 0 }, 180), { x: 100, y: 0, size: 600 })
})

test('zoom never cuts the square below 400 px of the original', () => {
  assert.equal(maxZoom({ width: 800, height: 600 }), 150)
  assert.equal(maxZoom({ width: 400, height: 400 }), 100)
  assert.equal(maxZoom({ width: 2000, height: 2000 }), 300)
  assert.equal(cropOf({ width: 800, height: 600 }, { zoom: 300, ox: 0, oy: 0 }, 180).size, 400)
})

test('dragging moves the square, but never off the image', () => {
  const img = { width: 800, height: 600 }
  // Dragging the image right shows more of its left side.
  assert.deepEqual(cropOf(img, { zoom: 100, ox: 30, oy: 0 }, 180), { x: 0, y: 0, size: 600 })
  assert.deepEqual(clampView(img, { zoom: 100, ox: 500, oy: 40 }, 180), { zoom: 100, ox: 30, oy: 0 })
})
