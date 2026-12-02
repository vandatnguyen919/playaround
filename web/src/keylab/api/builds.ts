import { API_BASE, get, keylab, type Schemas } from './client.ts'

// A member's saved builds (US-08): BLD-01 lists them, BLD-02 saves one with an
// Idempotency-Key so a retried click never makes two, BLD-04 renames or
// changes one with If-Match. A build's `version` is its ETag's value.

export type Build = Schemas['Build']
export type BuildInput = Schemas['BuildInput']
export type Layout = Build['layout']
export type PartsList = Schemas['PartsList']
export type PartsListItem = PartsList['items'][number]

export type BuildsPage = { data: Build[]; nextPageToken: string | null }

/** BLD-01: public and private, newest change first. */
export async function listMyBuilds(query: { page_size?: number; page_token?: string } = {}): Promise<BuildsPage> {
  const page = await get('/me/builds', { query })
  return { data: page.data, nextPageToken: page.page.nextPageToken ?? null }
}

/**
 * BLD-03, a build's link (US-09): public builds for anyone, private ones for
 * their owner. Rejects with 404 build_not_found for someone else's private
 * build, an unknown id or a deleted build.
 */
export function getBuild(id: string): Promise<Build> {
  return get('/builds/{id}', { path: { id } })
}

/**
 * BLD-08 (US-11): the build's share card as a PNG, drawn by the API. The
 * build's version is in the query so a rename or save shows the new card at
 * once; the API itself answers by ETag.
 */
export function shareImageUrl(build: Pick<Build, 'id' | 'version'>): string {
  return `${API_BASE}/builds/${encodeURIComponent(build.id)}/share-image?v=${build.version ?? 0}`
}

/** "night-thock-65.png", the file name Save image gives the card. */
export function shareImageFile(name: string): string {
  const slug = name
    .toLowerCase()
    .normalize('NFKD')
    .replace(/[^a-z0-9]+/g, '-')
    .replace(/^-+|-+$/g, '')
  return `${slug || 'keylab-build'}.png`
}

/** BLD-07 (US-10): what to buy for a build, for the same people as BLD-03. */
export function getPartsList(id: string): Promise<PartsList> {
  return get('/builds/{id}/parts-list', { path: { id } })
}

/** "72×" for pieces, "1 set" for a set (BuildsDesktop's quantity column). */
export function quantityLabel(item: Pick<PartsListItem, 'quantity' | 'unit'>): string {
  return item.unit === 'set' ? `${item.quantity} set` : `${item.quantity}×`
}

/** Copy list: one plain line per item, "1× 65% aluminum case (Gasket mount)". */
export function partsListText(items: PartsListItem[]): string {
  return items.map((i) => `${quantityLabel(i)} ${i.name}${i.note ? ` (${i.note})` : ''}`).join('\n')
}

/**
 * BLD-09 (US-13): saves the builds a guest kept in this browser, all private,
 * all or none. A 422 names each field as /builds/{i}/...
 */
export async function importGuestBuilds(builds: BuildInput[], idempotencyKey: string): Promise<Build[]> {
  const response = await keylab.post<Build[]>('/me/builds/imports', { builds }, {
    headers: { 'Content-Type': 'application/json', 'Idempotency-Key': idempotencyKey },
  })
  return response.data
}

/** BLD-02. Starts private. 422 names each part that is not offered any more. */
export async function createBuild(body: BuildInput, idempotencyKey: string): Promise<Build> {
  const response = await keylab.post<Build>('/builds', body, {
    headers: { 'Content-Type': 'application/json', 'Idempotency-Key': idempotencyKey },
  })
  return response.data
}

/** BLD-06 (US-15): a private copy of someone's public build, credited in copiedFrom. */
export async function copyBuild(id: string, idempotencyKey: string = crypto.randomUUID()): Promise<Build> {
  const response = await keylab.post<Build>(`/builds/${encodeURIComponent(id)}/copies`, undefined, {
    headers: { 'Idempotency-Key': idempotencyKey },
  })
  return response.data
}

/** The If-Match tag of a build as the API sent it. */
export function etagOf(build: Pick<Build, 'version'>): string {
  return `"${build.version ?? 0}"`
}

/**
 * BLD-04, JSON Merge Patch: fields left out keep their value. Rejects with
 * 412 precondition_failed when the build changed since `version`.
 */
export async function updateBuild(id: string, patch: Record<string, unknown>, version: number | undefined): Promise<Build> {
  const response = await keylab.patch<Build>(`/builds/${encodeURIComponent(id)}`, patch, {
    headers: { 'Content-Type': 'application/merge-patch+json', 'If-Match': etagOf({ version }) },
  })
  return response.data
}

/**
 * BLD-05: soft delete. Afterwards the build is 404 everywhere, its link
 * included. Rejects with 412 when the build changed since `version`.
 */
export async function deleteBuild(id: string, version: number | undefined): Promise<void> {
  await keylab.delete(`/builds/${encodeURIComponent(id)}`, { headers: { 'If-Match': etagOf({ version }) } })
}
