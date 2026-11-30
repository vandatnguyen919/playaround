import { test } from 'node:test'
import assert from 'node:assert/strict'
import { body, matchQuery, NO_ANSWERS, summary, waveBars } from './onboarding.ts'

test('skipped questions are sent as null', () => {
  assert.deepEqual(body(NO_ANSWERS), { experience: null, soundProfile: null, layout: null })
  assert.deepEqual(body({ experience: 'many', soundProfile: 'clacky', layout: 'tkl' }), {
    experience: 'many',
    soundProfile: 'clacky',
    layout: 'tkl',
  })
})

test('the step 3 chip names the layout, the sound and the experience', () => {
  assert.equal(summary({ experience: 'built_one', soundProfile: 'poppy', layout: 'full' }), '100% · POPPY SOUND · BUILT ONE BEFORE')
  assert.equal(summary(NO_ANSWERS), '65% · DEEP SOUND · NEW TO THIS')
})

test('the matching switch is the most popular recorded one with the chosen sound', () => {
  assert.deepEqual(matchQuery('deep'), { profile: 'deep', sound: 'recorded', sort: 'popular', page_size: 1 })
  assert.deepEqual(matchQuery(null), { sound: 'recorded', sort: 'popular', page_size: 1 })
})

test('a sound draws the same bars every time', () => {
  assert.deepEqual(waveBars(3), waveBars(3))
  assert.notDeepEqual(waveBars(3), waveBars(11))
  assert.equal(waveBars(3).length, 34)
})
