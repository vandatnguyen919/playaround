import { test } from 'node:test'
import assert from 'node:assert/strict'
import {
  charStates,
  codeFor,
  DEFAULT_ROOM,
  loadSettings,
  NO_TYPING,
  PROMPT,
  reverbFor,
  roomWord,
  saveSettings,
  stats,
  typeInto,
  type Typing,
} from './playground.ts'

/** Types `text` one character at a time, a second apart from t=1000. */
function typeAll(text: string, held: Typing = NO_TYPING, mode: 'test' | 'free' = 'test'): Typing {
  let t = held
  for (let i = 0; i < text.length; i++) {
    t = typeInto(t, t.text + text[i], 1000 + i * 1000, mode)
  }
  return t
}

test('before any typing the test reads 0 WPM, 100% and 0/44', () => {
  assert.deepEqual(stats(NO_TYPING), { wpm: 0, accuracy: '100%', progress: '0/44', done: false })
  assert.equal(PROMPT.length, 44)
})

test('a wrong character counts against accuracy, and fixing it does not undo the error', () => {
  let t = typeAll('quiz')
  assert.equal(t.typed, 4)
  assert.equal(t.errors, 1)
  assert.equal(stats(t).accuracy, '75%')
  t = typeInto(t, 'qui', 6000, 'test') // backspace
  t = typeInto(t, 'quie', 7000, 'test')
  assert.equal(t.errors, 1)
  assert.equal(stats(t).accuracy, '80%')
  assert.equal(stats(t).progress, '4/44')
})

test('WPM counts correct characters, five to a word, over the minutes since the first', () => {
  // 10 correct characters over 9 seconds: 2 words in 0.15 min = 13 WPM.
  const t = typeAll('quiet keys')
  assert.equal(t.now - t.start, 9000)
  assert.equal(stats(t).wpm, Math.round(2 / 0.15))
})

test('the whole line is done and the field stops at its length', () => {
  const t = typeAll(PROMPT)
  const s = stats(t)
  assert.equal(s.done, true)
  assert.equal(s.progress, '44/44')
  assert.equal(s.accuracy, '100%')
  const more = typeInto(t, `${PROMPT}xyz`, 99000, 'test')
  assert.equal(more.text, PROMPT)
  assert.equal(more.typed, t.typed)
})

test('free typing keeps the last 120 characters and no test counts', () => {
  const t = typeInto(NO_TYPING, 'a'.repeat(130), 1000, 'free')
  assert.equal(t.text.length, 120)
  assert.equal(t.typed, 0)
})

test('each character of the line is right, wrong, current or to come', () => {
  const states = charStates('qx')
  assert.deepEqual(states.slice(0, 4).map((c) => c.state), ['right', 'wrong', 'current', 'todo'])
})

test('a key from a phone keyboard with no code still names a board key', () => {
  assert.equal(codeFor('KeyQ', 'q'), 'KeyQ')
  assert.equal(codeFor('', 'q'), 'KeyQ')
  assert.equal(codeFor('', '7'), 'Digit7')
  assert.equal(codeFor('', ' '), 'Space')
  assert.equal(codeFor('', 'Unidentified'), 'Unidentified')
})

test("the room slider's start plays the build's own room, 0 is dry, the top is a hall", () => {
  assert.equal(reverbFor(0.12, DEFAULT_ROOM), 0.12)
  assert.equal(reverbFor(0.2, DEFAULT_ROOM), 0.2)
  assert.equal(reverbFor(0.12, 0), 0)
  assert.equal(reverbFor(0.12, 1), 0.4)
  assert.ok(reverbFor(0.12, 0.6) > 0.12 && reverbFor(0.12, 0.6) < 0.4)
  assert.deepEqual([roomWord(0.1), roomWord(0.25), roomWord(0.7)], ['DRY', 'SMALL ROOM', 'HALL'])
})

test('volume and room are kept, and anything unreadable falls back to 80% and a small room', () => {
  const store = new Map<string, string>()
  const storage = { getItem: (k: string) => store.get(k) ?? null, setItem: (k: string, v: string) => void store.set(k, v) }
  assert.deepEqual(loadSettings(storage), { volume: 0.8, room: 0.25 })
  saveSettings({ volume: 0.35, room: 0.9 }, storage)
  assert.deepEqual(loadSettings(storage), { volume: 0.35, room: 0.9 })
  store.set('keylab.playground', '{"volume": 7, "room": "loud"}')
  assert.deepEqual(loadSettings(storage), { volume: 1, room: 0.25 })
  store.set('keylab.playground', 'not json')
  assert.deepEqual(loadSettings(storage), { volume: 0.8, room: 0.25 })
  const blocked = { getItem: () => { throw new Error('blocked') } }
  assert.deepEqual(loadSettings(blocked), { volume: 0.8, room: 0.25 })
})
