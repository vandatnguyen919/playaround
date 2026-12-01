import { test } from 'node:test'
import assert from 'node:assert/strict'
import { shareImageFile, shareImageUrl } from './builds.ts'

test('the share card URL is BLD-08 with the version, so a new save shows a new card', () => {
  assert.equal(shareImageUrl({ id: 'b 1', version: 3 }), '/bff/keylab/v1/builds/b%201/share-image?v=3')
})

test('Save image names the file after the build', () => {
  assert.equal(shareImageFile('Night Thock 65'), 'night-thock-65.png')
  assert.equal(shareImageFile('  Café · Clack!  '), 'cafe-clack.png')
  assert.equal(shareImageFile('🎹'), 'keylab-build.png')
})
