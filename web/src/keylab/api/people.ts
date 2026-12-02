import { get, keylab, type Schemas } from './client.ts'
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

export type UserRef = Schemas['UserRef']
export type FollowStatus = 'following' | 'requested'

/** SOC-07 (US-18): follow, or ask to follow a private profile. Idempotent. */
export async function follow(username: string): Promise<FollowStatus> {
  const { data } = await keylab.put<{ status: FollowStatus }>(`/me/following/${encodeURIComponent(username)}`)
  return data.status
}

/** SOC-07: unfollow, or cancel a request. Idempotent. */
export async function unfollow(username: string): Promise<void> {
  await keylab.delete(`/me/following/${encodeURIComponent(username)}`)
}

/** SOC-08: who follows them, or whom they follow, newest first. */
export async function listPeople(username: string, which: 'followers' | 'following', query: PageQuery = {}): Promise<Page<UserRef>> {
  const page =
    which === 'followers'
      ? await get('/users/{username}/followers', { path: { username }, query })
      : await get('/users/{username}/following', { path: { username }, query })
  return { data: page.data, nextPageToken: page.page.nextPageToken ?? null }
}

/** SOC-11 (US-20): the community gallery; featured is one page of up to four, in slot order. */
export async function listCommunityBuilds(filter: 'featured' | 'new' | 'popular', query: PageQuery = {}): Promise<Page<Build>> {
  const page = await get('/community/builds', { query: { filter, ...query } })
  return { data: page.data, nextPageToken: page.page.nextPageToken ?? null }
}

/** SOC-09 (US-21): like a build. Idempotent. */
export async function likeBuild(id: string): Promise<void> {
  await keylab.put(`/me/likes/${encodeURIComponent(id)}`)
}

/** SOC-09: unlike a build. Idempotent. */
export async function unlikeBuild(id: string): Promise<void> {
  await keylab.delete(`/me/likes/${encodeURIComponent(id)}`)
}

/** SOC-03 (US-21): builds they liked, newest like first, each with its author. */
export async function listUserLikes(username: string, query: PageQuery = {}): Promise<Page<Build>> {
  const page = await get('/users/{username}/likes', { path: { username }, query })
  return { data: page.data, nextPageToken: page.page.nextPageToken ?? null }
}

export type ReportReason = 'spam' | 'offensive' | 'impersonation' | 'other'

/** SOC-12 (US-23): report a build or a profile; it lands in the moderation queue once. */
export async function report(body: { targetType: 'build' | 'profile'; targetId: string; reason: ReportReason; note?: string }): Promise<void> {
  await keylab.post('/reports', body, { headers: { 'Content-Type': 'application/json' } })
}

/** SOC-13 (US-23): block someone. Idempotent. */
export async function block(username: string): Promise<void> {
  await keylab.put(`/me/blocks/${encodeURIComponent(username)}`)
}

/** SOC-13: unblock. Idempotent. */
export async function unblock(username: string): Promise<void> {
  await keylab.delete(`/me/blocks/${encodeURIComponent(username)}`)
}

/** SOC-13: the people I blocked, newest first. */
export async function listBlocks(query: PageQuery = {}): Promise<Page<UserRef>> {
  const page = await get('/me/blocks', { query })
  return { data: page.data, nextPageToken: page.page.nextPageToken ?? null }
}
