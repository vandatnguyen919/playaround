import type { Schemas } from '../api/client.ts'

// What My profile and a public profile show under the header (US-16, US-17),
// from ProfileDesktop and ProfileMobile: the five stat tiles, the sound
// signature meter, the four badges and the tabs. Pure, so it is tested on its
// own (profileView.test.ts).

export type ProfileStats = Schemas['ProfileStats']
export type SoundSignature = Schemas['SoundSignature']
export type Badge = Schemas['Badge']
export type TabKey = 'builds' | 'liked' | 'collections' | 'activity'

export type StatTile = { key: keyof ProfileStats; label: string; accent: string; value: string }

const STATS: Array<Omit<StatTile, 'value'>> = [
  { key: 'builds', label: 'Builds', accent: '#FFD24D' },
  { key: 'likesReceived', label: 'Likes received', accent: '#F16B53' },
  { key: 'followers', label: 'Followers', accent: '#99D6FF' },
  { key: 'following', label: 'Following', accent: '#C6F079' },
  { key: 'switchesTried', label: 'Switches tried', accent: '#2C2A5A' },
]

/** The five tiles; a count the API leaves out has no source yet and shows a dash. */
export function statTiles(stats: ProfileStats | undefined): StatTile[] {
  return STATS.map((s) => {
    const n = stats?.[s.key]
    return { ...s, value: typeof n === 'number' ? n.toLocaleString('en-US') : '—' }
  })
}

export const TICKS = 28
export const ZONES = ['muted', 'deep', 'poppy', 'clacky'] as const

/** The meter's 28 ticks: ink before the marker, the coral marker, then white; each a little taller. */
export function meterTicks(position: number): Array<{ height: number; color: string }> {
  const on = Math.round((Math.max(0, Math.min(100, position)) / 100) * (TICKS - 1))
  return Array.from({ length: TICKS }, (_, i) => ({
    height: i === on ? 30 : 8 + Math.round((i / (TICKS - 1)) * 12),
    color: i === on ? '#F16B53' : i < on ? '#2C2A5A' : '#FFFFFF',
  }))
}

/** Where a profile sits when the API gives no position: its zone's centre. */
export function positionOf(sig: SoundSignature): number {
  if (typeof sig.position === 'number') return sig.position
  return { muted: 12, deep: 37, poppy: 63, clacky: 88 }[sig.profile ?? 'deep'] ?? 50
}

export function profileWord(profile: string | undefined): string {
  return profile ? profile.charAt(0).toUpperCase() + profile.slice(1) : 'Mixed'
}

/** "65%", "TKL", "100%" for the go-to layout. */
export function layoutWord(layout: string | undefined): string {
  if (!layout) return '—'
  if (layout === 'tkl') return 'TKL'
  if (layout === 'full') return '100%'
  return `${layout}%`
}

export type BadgeKind = 'first-build' | 'tried-25' | 'mod-master' | 'featured'
export const BADGES: Array<{ kind: BadgeKind; name: string; color: string; hint: string }> = [
  { kind: 'first-build', name: 'First build', color: '#C6F079', hint: 'Save your first build' },
  { kind: 'tried-25', name: 'Tried 25 switches', color: '#99D6FF', hint: 'Play 25 different switches' },
  { kind: 'mod-master', name: 'Mod master', color: '#FFD24D', hint: 'Save a build with three or more mods' },
  { kind: 'featured', name: 'Featured on landing', color: '#F16B53', hint: 'Get a build featured on the landing page' },
]

/** "MAR 2026". */
export function monthYear(iso: string | undefined): string {
  if (!iso) return ''
  const d = new Date(iso)
  if (Number.isNaN(d.getTime())) return ''
  return d.toLocaleDateString('en-US', { month: 'short', year: 'numeric', timeZone: 'UTC' }).toUpperCase()
}

export type BadgeView = { kind: BadgeKind; name: string; color: string; hint: string; earned: boolean; date: string }

/** The four badges in the design's order. The owner sees the ones still to earn; a visitor sees only earned ones. */
export function badgeViews(earned: Badge[] | undefined, own: boolean): BadgeView[] {
  const by = new Map((earned ?? []).map((b) => [b.slug, b]))
  return BADGES.map((b) => {
    const got = by.get(b.kind)
    return { ...b, earned: !!got, date: monthYear(got?.earnedAt) }
  }).filter((b) => own || b.earned)
}

export const TAB_LABEL: Record<TabKey, string> = { builds: 'Builds', liked: 'Liked', collections: 'Collections', activity: 'Activity' }
