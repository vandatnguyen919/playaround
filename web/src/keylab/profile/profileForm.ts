// The Edit profile form (US-24), from EditProfileDesktop.dc.html: the same
// rules and messages as keylab-api's ProfileRules, so most mistakes show
// before Save. The server stays the judge (taken usernames, races).

export type ProfileForm = {
  name: string
  user: string
  bio: string
  loc: string
  web: string
  yt: string
  ig: string
  dc: string
}

export type FormField = keyof ProfileForm

export const BIO_MAX = 160
export const NAME_MAX = 40
export const LOC_MAX = 40

/** API field pointers to form fields, for a 409 or 422 from ME-02. */
export const POINTER_FIELDS: Record<string, FormField> = {
  displayName: 'name',
  username: 'user',
  bio: 'bio',
  location: 'loc',
  'links.website': 'web',
  'links.youtube': 'yt',
  'links.instagram': 'ig',
  'links.discord': 'dc',
}

/** Names in the "Fix N fields to save: …" summary. */
export const FIELD_NAMES: Record<FormField, string> = {
  name: 'display name',
  user: 'username',
  bio: 'bio',
  loc: 'location',
  web: 'website',
  yt: 'YouTube',
  ig: 'Instagram',
  dc: 'Discord',
}

export const FIELD_ORDER: FormField[] = ['name', 'user', 'bio', 'loc', 'web', 'yt', 'ig', 'dc']

type MeLike = {
  displayName?: string
  username: string
  bio?: string
  location?: string
  links?: { website?: string; youtube?: string; instagram?: string; discord?: string }
}

export function formOf(me: MeLike): ProfileForm {
  return {
    name: me.displayName ?? '',
    user: me.username,
    bio: me.bio ?? '',
    loc: me.location ?? '',
    web: me.links?.website ?? '',
    yt: me.links?.youtube ?? '',
    ig: me.links?.instagram ?? '',
    dc: me.links?.discord ?? '',
  }
}

/** Characters as a person counts them, not UTF-16 units. */
export function charCount(text: string): number {
  return Array.from(text).length
}

export type UsernameShape = 'ok' | 'empty' | 'invalid'

export function usernameShape(user: string): UsernameShape {
  if (!user) {
    return 'empty'
  }
  return /^[a-z0-9._]{3,20}$/.test(user) ? 'ok' : 'invalid'
}

/** The message for each field that breaks a rule the browser can check. */
export function fieldErrors(form: ProfileForm): Partial<Record<FormField, string>> {
  const errors: Partial<Record<FormField, string>> = {}
  if (!form.name.trim()) {
    errors.name = 'Add a display name.'
  } else if (charCount(form.name.trim()) > NAME_MAX) {
    errors.name = `Use ${NAME_MAX} characters or fewer.`
  }
  const shape = usernameShape(form.user)
  if (shape === 'empty') {
    errors.user = 'Pick a username.'
  } else if (shape === 'invalid') {
    errors.user = '3–20 characters: lowercase letters, numbers, dots or underscores.'
  }
  if (charCount(form.bio) > BIO_MAX) {
    errors.bio = `Use ${BIO_MAX} characters or fewer.`
  }
  if (charCount(form.loc.trim()) > LOC_MAX) {
    errors.loc = `Use ${LOC_MAX} characters or fewer.`
  }
  if (form.web && !/^https?:\/\/[^\s.]+\.[^\s]{2,}$/.test(form.web)) {
    errors.web = 'Start with https:// and include a domain, like https://you.example.'
  }
  if (form.yt && !/^[A-Za-z0-9._-]{3,30}$/.test(form.yt)) {
    errors.yt = 'Use only your handle, without spaces or the @.'
  }
  if (form.ig && !/^[A-Za-z0-9._]{1,30}$/.test(form.ig)) {
    errors.ig = 'Use letters, numbers, dots and underscores.'
  }
  if (form.dc && !/^[a-z0-9._]{2,32}$/.test(form.dc)) {
    errors.dc = '2–32 lowercase letters, numbers, dots or underscores.'
  }
  return errors
}

/** "Fix 2 fields to save: username, website." */
export function errorSummary(errors: Partial<Record<FormField, string>>): string {
  const bad = FIELD_ORDER.filter((field) => errors[field])
  return `Fix ${bad.length} ${bad.length > 1 ? 'fields' : 'field'} to save: ${bad.map((f) => FIELD_NAMES[f]).join(', ')}.`
}

/** What the person typed, cleaned as the design's inputs clean it. */
export function cleanInput(field: FormField, value: string): string {
  switch (field) {
    case 'user':
      return value.trim().toLowerCase().replace(/^@/, '')
    case 'yt':
    case 'ig':
      return value.trim().replace(/^@/, '')
    case 'web':
    case 'dc':
      return value.trim()
    case 'bio':
      return Array.from(value).slice(0, BIO_MAX).join('')
    default:
      return value
  }
}

/**
 * The JSON Merge Patch from the saved profile to the form: only what
 * changed, an emptied link as null.
 */
export function patchOf(saved: ProfileForm, form: ProfileForm): Record<string, unknown> {
  const patch: Record<string, unknown> = {}
  if (form.name.trim() !== saved.name) patch.displayName = form.name.trim()
  if (form.user !== saved.user) patch.username = form.user
  if (form.bio.trim() !== saved.bio) patch.bio = form.bio.trim()
  if (form.loc.trim() !== saved.loc) patch.location = form.loc.trim()
  const links: Record<string, string | null> = {}
  const pairs: Array<[FormField, string]> = [
    ['web', 'website'],
    ['yt', 'youtube'],
    ['ig', 'instagram'],
    ['dc', 'discord'],
  ]
  for (const [field, key] of pairs) {
    if (form[field] !== saved[field]) {
      links[key] = form[field] === '' ? null : form[field]
    }
  }
  if (Object.keys(links).length > 0) patch.links = links
  return patch
}

/** One letter per word of the name, at most two; "?" with no name. */
export function initialsOf(name: string): string {
  const letters = name
    .trim()
    .split(/\s+/)
    .filter(Boolean)
    .slice(0, 2)
    .map((word) => Array.from(word)[0])
    .join('')
  return (letters || '?').toUpperCase()
}

/** "Joined Mar 2026". */
export function joinedLabel(joinedAt: string | undefined): string {
  if (!joinedAt) {
    return ''
  }
  const date = new Date(joinedAt)
  if (Number.isNaN(date.getTime())) {
    return ''
  }
  return `Joined ${date.toLocaleDateString('en-US', { month: 'short', year: 'numeric', timeZone: 'UTC' })}`
}

// --- Daily driver and public tabs (US-26) --------------------------------------

export type TabKey = 'builds' | 'liked' | 'collections' | 'activity'
export type Tabs = Record<TabKey, boolean>
export type Pins = { dailyDriver: string | null; tabs: Tabs; avatarColor: string }

export const ALL_TABS: Tabs = { builds: true, liked: true, collections: true, activity: true }

/** EditProfileDesktop's Public tabs rows, in order. */
export const TAB_ROWS: Array<{ key: TabKey; label: string; desc: string }> = [
  { key: 'builds', label: 'Builds', desc: 'Your public builds.' },
  { key: 'liked', label: 'Liked', desc: 'Builds you’ve liked from other people.' },
  { key: 'collections', label: 'Collections', desc: 'Only public collections are shown.' },
  { key: 'activity', label: 'Activity', desc: 'Your timeline: builds, follows, switches tried.' },
]

type PinsLike = { dailyDriver?: { id?: string } | null; publicTabs?: Partial<Tabs>; avatarColor?: string }

export function pinsOf(me: PinsLike): Pins {
  return {
    dailyDriver: me.dailyDriver?.id ?? null,
    tabs: { ...ALL_TABS, ...(me.publicTabs ?? {}) },
    avatarColor: me.avatarColor ?? '#FFD24D',
  }
}

/** ME-02's part for the pin, tabs and avatar colour: only what changed; each tab on its own. */
export function pinsPatchOf(saved: Pins, now: Pins): Record<string, unknown> {
  const patch: Record<string, unknown> = {}
  if (now.dailyDriver !== saved.dailyDriver) patch.dailyDriverBuildId = now.dailyDriver
  const tabs: Partial<Tabs> = {}
  for (const { key } of TAB_ROWS) {
    if (now.tabs[key] !== saved.tabs[key]) tabs[key] = now.tabs[key]
  }
  if (Object.keys(tabs).length > 0) patch.publicTabs = tabs
  if (now.avatarColor !== saved.avatarColor) patch.avatarColor = now.avatarColor
  return patch
}
