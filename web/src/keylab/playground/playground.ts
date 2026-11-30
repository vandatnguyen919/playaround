// The sound playground (US-14): PlaygroundDesktop and PlaygroundMobile.
// Everything here is pure or touches only localStorage, so it is tested on
// its own (playground.test.ts): the typing test's numbers, the room and
// volume the strokes play with, the ambients and the kept settings.

/** The typing test's line (PlaygroundDesktop's PROMPT). */
export const PROMPT = 'quiet keys make the best late night thoughts'

export type Mode = 'free' | 'test'

/** What has been typed in the field, with the test's running counts. */
export type Typing = {
  text: string
  /** When the first character came in (ms), 0 before. */
  start: number
  /** The latest change (ms). */
  now: number
  /** Characters added, and how many of them were wrong, for accuracy. */
  typed: number
  errors: number
}

export const NO_TYPING: Typing = { text: '', start: 0, now: 0, typed: 0, errors: 0 }

/**
 * The field's new value. In the test it stops at the line's length and each
 * added character counts, wrong ones as errors; free typing keeps the last
 * 120 characters.
 */
export function typeInto(held: Typing, value: string, now: number, mode: Mode): Typing {
  if (mode === 'free') {
    return { ...held, text: value.slice(-120), now }
  }
  const text = value.slice(0, PROMPT.length)
  const next: Typing = { ...held, text, now, start: held.start || now }
  if (value.length > held.text.length && held.text.length < PROMPT.length) {
    const i = Math.min(value.length, PROMPT.length) - 1
    next.typed = held.typed + 1
    next.errors = held.errors + (value[i] !== PROMPT[i] ? 1 : 0)
  }
  return next
}

export type Stats = { wpm: number; accuracy: string; progress: string; done: boolean }

/** WPM counts correct characters, five to a word; accuracy counts every added character. */
export function stats(held: Typing): Stats {
  let correct = 0
  for (let i = 0; i < held.text.length && i < PROMPT.length; i++) {
    if (held.text[i] === PROMPT[i]) correct++
  }
  const minutes = held.start ? Math.max((held.now - held.start) / 60000, 1 / 60) : 0
  const wpm = minutes ? Math.round(correct / 5 / minutes) : 0
  const accuracy = held.typed ? Math.round((100 * Math.max(0, held.typed - held.errors)) / held.typed) : 100
  const shown = Math.min(held.text.length, PROMPT.length)
  return { wpm, accuracy: `${accuracy}%`, progress: `${shown}/${PROMPT.length}`, done: held.text.length >= PROMPT.length }
}

export type CharState = 'todo' | 'right' | 'wrong' | 'current'

/** Each character of the line: typed right, typed wrong, the next one, or still to come. */
export function charStates(text: string): { ch: string; state: CharState }[] {
  return PROMPT.split('').map((ch, i) => {
    const t = text[i]
    if (i === text.length) return { ch, state: 'current' }
    if (t === undefined) return { ch, state: 'todo' }
    return { ch, state: t === ch ? 'right' : 'wrong' }
  })
}

/**
 * The board key a key press means (the design's codeFor): the event's code,
 * or one made from its key when a phone's keyboard sends none.
 */
export function codeFor(code: string, key: string): string {
  if (code) return code
  if (/^[a-z]$/i.test(key)) return `Key${key.toUpperCase()}`
  if (/^\d$/.test(key)) return `Digit${key}`
  if (key === ' ') return 'Space'
  return key
}

// --- Room and volume ------------------------------------------------------------------

/** The room slider's start: the build's own room. */
export const DEFAULT_ROOM = 0.25
export const DEFAULT_VOLUME = 0.8
/** BLD-10's ceiling for reverbMix. */
const MAX_REVERB = 0.4

/**
 * The room mix a stroke plays with: the build's own (`recipeMix`) at the
 * slider's start, none at 0, more toward a hall above it.
 */
export function reverbFor(recipeMix: number | undefined, room: number): number {
  const base = recipeMix ?? 0.12
  const mix = room <= DEFAULT_ROOM ? (base * room) / DEFAULT_ROOM : base + ((MAX_REVERB - base) * (room - DEFAULT_ROOM)) / (1 - DEFAULT_ROOM)
  return Math.round(Math.min(MAX_REVERB, Math.max(0, mix)) * 1000) / 1000
}

/** The word beside the room slider (the design's bands). */
export function roomWord(room: number): string {
  if (room < 0.15) return 'DRY'
  if (room < 0.5) return 'SMALL ROOM'
  return 'HALL'
}

// --- Ambients --------------------------------------------------------------------------

export type AmbientId = 'off' | 'desk' | 'cafe' | 'night'

/** The scene behind the board and its quiet noise bed (PlaygroundDesktop's AMB). */
export const AMBIENTS: { id: AmbientId; label: string; filter?: BiquadFilterType; hz?: number; gain?: number }[] = [
  { id: 'off', label: 'Off' },
  { id: 'desk', label: 'Desk', filter: 'lowpass', hz: 380, gain: 0.05 },
  { id: 'cafe', label: 'Café', filter: 'bandpass', hz: 850, gain: 0.07 },
  { id: 'night', label: 'Night', filter: 'lowpass', hz: 220, gain: 0.03 },
]

// --- Kept settings -----------------------------------------------------------------------

const KEY = 'keylab.playground'

export type Settings = { volume: number; room: number }

const clamp01 = (v: unknown, fallback: number) => (typeof v === 'number' && Number.isFinite(v) ? Math.min(1, Math.max(0, v)) : fallback)

/** Volume and room as this browser last left them; the design's 80% and small room before that. */
export function loadSettings(storage: Pick<Storage, 'getItem'> | undefined = globalThis.localStorage): Settings {
  try {
    const raw = storage?.getItem(KEY)
    const held = raw ? (JSON.parse(raw) as Record<string, unknown>) : {}
    return { volume: clamp01(held?.volume, DEFAULT_VOLUME), room: clamp01(held?.room, DEFAULT_ROOM) }
  } catch {
    return { volume: DEFAULT_VOLUME, room: DEFAULT_ROOM }
  }
}

export function saveSettings(settings: Settings, storage: Pick<Storage, 'setItem'> | undefined = globalThis.localStorage): void {
  try {
    storage?.setItem(KEY, JSON.stringify(settings))
  } catch {
    // Blocked storage: the settings last as long as the page.
  }
}
