import { get, type Schemas } from './client.ts'
import type { Build } from './builds.ts'

// Someone's profile as visitors see it (US-17): SOC-01 the profile, SOC-02
// their builds, SOC-04 and SOC-05 collections, SOC-06 activity. Guests are
// welcome. A private profile answers `restricted: true`; its lists and any
// tab its owner hid reject with 403 (`profile_private`, `tab_private`).

export type PublicProfile = Schemas['PublicProfile']
export type Collection = Schemas['Collection']
export type ActivityItem = Schemas['ActivityItem']

export type Page<T> = { data: T[]; nextPageToken: string | null }
type PageQuery = { page_size?: number; page_token?: string }

export function getUser(username: string): Promise<PublicProfile> {
  return get('/users/{username}', { path: { username } })
}

export async function listUserBuilds(username: string, query: PageQuery = {}): Promise<Page<Build>> {
  const page = await get('/users/{username}/builds', { path: { username }, query })
  return { data: page.data, nextPageToken: page.page.nextPageToken ?? null }
}

export async function listUserCollections(username: string, query: PageQuery = {}): Promise<Page<Collection>> {
  const page = await get('/users/{username}/collections', { path: { username }, query })
  return { data: page.data, nextPageToken: page.page.nextPageToken ?? null }
}

export function getCollection(id: string): Promise<Collection> {
  return get('/collections/{id}', { path: { id } })
}

export async function listUserActivity(username: string, query: PageQuery = {}): Promise<Page<ActivityItem>> {
  const page = await get('/users/{username}/activity', { path: { username }, query })
  return { data: page.data, nextPageToken: page.page.nextPageToken ?? null }
}
