import type { Experience, Onboarding, OnboardingLayout, SoundProfile } from '../api/onboarding.ts'
import type { LibraryQuery } from '../api/switches.ts'

// US-01's three questions, from MktOnboarding.dc.html: the choices, their
// copy, and what the answers set up in the builder.

export type Step = 1 | 2 | 3

export const STEP_NAMES = ['Experience', 'Sound', 'Layout'] as const

export const LEVELS: { id: Experience; title: string; desc: string; phoneDesc: string; n: number }[] = [
  { id: 'new', title: 'New to this', desc: 'Explain switches, mods and layouts as I go.', phoneDesc: 'Explain switches, mods and layouts as I go.', n: 1 },
  { id: 'built_one', title: 'Built one before', desc: 'I know the basics. Show me the specs.', phoneDesc: 'I know the basics. Show me the specs.', n: 2 },
  { id: 'many', title: 'I build a lot', desc: 'Skip the tips. Give me force curves and raw numbers.', phoneDesc: 'Skip the tips. Give me force curves.', n: 3 },
]

/** A short synthesized keystroke per sound, as the design plays it before any switch is picked. */
export type Sample = { pitch: number; bright: number; decay: number; thump: number; vol: number }

export const SOUNDS: { id: SoundProfile; name: string; like: string; seed: number; sample: Sample }[] = [
  { id: 'deep', name: 'Deep', like: 'THOCK', seed: 3, sample: { pitch: 470, bright: 0.2, decay: 66, thump: 1, vol: 0.7 } },
  { id: 'poppy', name: 'Poppy', like: 'POP', seed: 11, sample: { pitch: 1000, bright: 0.5, decay: 56, thump: 0.7, vol: 0.74 } },
  { id: 'clacky', name: 'Clacky', like: 'CLACK', seed: 19, sample: { pitch: 1450, bright: 0.7, decay: 42, thump: 0.35, vol: 0.66 } },
  { id: 'muted', name: 'Muted', like: 'HUSH', seed: 27, sample: { pitch: 380, bright: 0.08, decay: 34, thump: 0.4, vol: 0.3 } },
]

export const LAYOUTS: { id: OnboardingLayout; label: string; keys: number; width: number }[] = [
  { id: '60', label: '60%', keys: 61, width: 600 },
  { id: '65', label: '65%', keys: 68, width: 700 },
  { id: '75', label: '75%', keys: 84, width: 700 },
  { id: 'tkl', label: 'TKL', keys: 87, width: 760 },
  { id: 'full', label: '100%', keys: 104, width: 760 },
]

export const DEFAULT_LAYOUT: OnboardingLayout = '65'

export type Answers = { experience: Experience | null; soundProfile: SoundProfile | null; layout: OnboardingLayout | null }

/** Nothing answered yet. Step 3 starts on 65% (the design's default) when the member gets there. */
export const NO_ANSWERS: Answers = { experience: null, soundProfile: null, layout: null }

/** What ME-06 is sent: a skipped question is null. */
export function body(answers: Answers): Onboarding {
  return { experience: answers.experience, soundProfile: answers.soundProfile, layout: answers.layout }
}

/** "65% · DEEP SOUND · BUILT ONE BEFORE", the chip under the step 3 keyboard. */
export function summary(answers: Answers): string {
  const layout = LAYOUTS.find((l) => l.id === answers.layout) ?? LAYOUTS[1]
  const sound = SOUNDS.find((s) => s.id === answers.soundProfile)?.name ?? 'Deep'
  const level = LEVELS.find((l) => l.id === answers.experience)?.title ?? LEVELS[0].title
  return `${layout.label} · ${sound} sound · ${level}`.toUpperCase()
}

/**
 * CAT-01 for the switch that matches the chosen sound: the most popular
 * recorded one with that sound profile. Without a sound, the most popular
 * recorded switch.
 */
export function matchQuery(sound: SoundProfile | null): LibraryQuery {
  return { ...(sound ? { profile: sound } : {}), sound: 'recorded', sort: 'popular', page_size: 1 }
}

/** Seeded bars for a sound's little waveform: the same shape every visit. */
export function waveBars(seed: number, count = 34): number[] {
  let x = seed * 9301 + 49297
  const out: number[] = []
  for (let i = 0; i < count; i++) {
    x = (x * 9301 + 49297) % 233280
    const noise = x / 233280
    out.push(Math.max(0.08, (0.35 + noise * 0.65) * (1 - (i / count) * 0.75)))
  }
  return out
}
