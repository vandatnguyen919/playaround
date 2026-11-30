import { test } from 'node:test'
import assert from 'node:assert/strict'
import { partsListText, shareImageFile, shareImageUrl } from './builds.ts'

test('the share card URL is BLD-08 with the version, so a new save shows a new card', () => {
  assert.equal(shareImageUrl({ id: 'b 1', version: 3 }), '/bff/keylab/v1/builds/b%201/share-image?v=3')
})

test('Save image names the file after the build', () => {
  assert.equal(shareImageFile('Night Thock 65'), 'night-thock-65.png')
  assert.equal(shareImageFile('  Café · Clack!  '), 'cafe-clack.png')
  assert.equal(shareImageFile('🎹'), 'keylab-build.png')
})

test('Copy list writes one plain line per item, sets as "1 set"', () => {
  const text = partsListText([
    { part: 'case', name: '65% aluminum case', quantity: 1, unit: 'each', note: 'Gasket mount', shopUrl: null },
    { part: 'switches', name: 'Milk Yellow switches', quantity: 72, unit: 'each', note: '68 + 4 spare', shopUrl: null },
    { part: 'keycaps', name: 'Keycaps · Navy Mustard', quantity: 1, unit: 'set', note: 'PBT · Cherry', shopUrl: null },
  ])
  assert.equal(
    text,
    '1× 65% aluminum case (Gasket mount)\n72× Milk Yellow switches (68 + 4 spare)\n1 set Keycaps · Navy Mustard (PBT · Cherry)',
  )
})
