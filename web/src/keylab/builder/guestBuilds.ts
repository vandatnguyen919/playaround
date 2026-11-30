import type { BuildInput } from '../api/builds.ts'

// US-13: the builds a guest saves before signing in, kept in this browser
// (localStorage, "keylab.guestBuilds"), at most 3. After sign-in the app sends
// them to BLD-09 with the list's Idempotency-Key, so a retry never saves them
// twice, and clears them only once the API has saved them.

export const GUEST_KEY = 'keylab.guestBuilds'
export const MAX_GUEST_BUILDS = 3

export type GuestBuilds = {
  /** The Idempotency-Key for importing this exact list; a new one whenever the list changes. */
  key: string
  builds: BuildInput[]
}

type Storage = Pick<globalThis.Storage, 'getItem' | 'setItem' | 'removeItem'>

function store(): Storage | null {
  try {
    return window.localStorage
  } catch {
    return null
  }
}

export function loadGuestBuilds(storage: Storage | null = store()): GuestBuilds | null {
  try {
    const raw = storage?.getItem(GUEST_KEY)
    if (!raw) return null
    const held = JSON.parse(raw) as Partial<GuestBuilds>
    if (typeof held.key !== 'string' || !Array.isArray(held.builds) || held.builds.length === 0) return null
    return { key: held.key, builds: held.builds.slice(-MAX_GUEST_BUILDS) }
  } catch {
    return null
  }
}

/** The parts of a build, without its name, to tell the same build saved twice. */
function partsOf(input: BuildInput): string {
  const { name: _name, visibility: _visibility, ...parts } = input
  return JSON.stringify(parts)
}

/**
 * Keeps a guest's build: the same parts again replace the earlier copy, and a
 * fourth build pushes out the oldest. Returns how many are kept now.
 */
export function keepGuestBuild(input: BuildInput, storage: Storage | null = store(), newKey: () => string = () => crypto.randomUUID()): number {
  const held = loadGuestBuilds(storage)?.builds ?? []
  const builds = [...held.filter((b) => partsOf(b) !== partsOf(input)), { ...input, visibility: 'private' as const }].slice(-MAX_GUEST_BUILDS)
  try {
    storage?.setItem(GUEST_KEY, JSON.stringify({ key: newKey(), builds } satisfies GuestBuilds))
  } catch {
    return 0
  }
  return builds.length
}

/** Called only after BLD-09 saved them. */
export function clearGuestBuilds(storage: Storage | null = store()): void {
  try {
    storage?.removeItem(GUEST_KEY)
  } catch {
    // Nothing kept, nothing to clear.
  }
}
