import { keylab } from './client.ts'
import type { Collection } from './people.ts'

// SOC-10 (US-22): a member's collections. A create sends an Idempotency-Key
// so a retried click never makes two; a change sends If-Match with the
// collection's version, which is its ETag.

export type CollectionTarget = { kind: 'build'; id: string } | { kind: 'switch'; slug: string }

/** The If-Match tag of a collection as the API sent it. */
export function collectionTag(c: Pick<Collection, 'version'>): string {
  return `"${c.version ?? 0}"`
}

export async function createCollection(
  body: { name: string; description?: string | null; visibility?: 'public' | 'private' },
  idempotencyKey: string = crypto.randomUUID(),
): Promise<Collection> {
  const { data } = await keylab.post<Collection>('/me/collections', body, {
    headers: { 'Content-Type': 'application/json', 'Idempotency-Key': idempotencyKey },
  })
  return data
}

/** JSON Merge Patch: fields left out keep their value; null clears the description. */
export async function updateCollection(
  c: Pick<Collection, 'id' | 'version'>,
  patch: { name?: string; description?: string | null; visibility?: 'public' | 'private' },
): Promise<Collection> {
  const { data } = await keylab.patch<Collection>(`/collections/${encodeURIComponent(c.id)}`, patch, {
    headers: { 'Content-Type': 'application/merge-patch+json', 'If-Match': collectionTag(c) },
  })
  return data
}

export async function deleteCollection(id: string): Promise<void> {
  await keylab.delete(`/collections/${encodeURIComponent(id)}`)
}

/** Adds a build or a switch; the answer is the whole collection. 409 already_in_collection if it is there. */
export async function addToCollection(id: string, target: CollectionTarget): Promise<Collection> {
  const body = target.kind === 'build' ? { kind: 'build', targetId: target.id } : { kind: 'switch', targetId: target.slug }
  const { data } = await keylab.post<Collection>(`/collections/${encodeURIComponent(id)}/items`, body, {
    headers: { 'Content-Type': 'application/json' },
  })
  return data
}

export async function removeFromCollection(id: string, itemId: string): Promise<void> {
  await keylab.delete(`/collections/${encodeURIComponent(id)}/items/${encodeURIComponent(itemId)}`)
}

/** The item in `c` that is `target`, if any. */
export function itemOf(c: Collection, target: CollectionTarget): string | null {
  for (const i of c.items ?? []) {
    if (target.kind === 'build' && i.kind === 'build' && i.build?.id === target.id) return i.id
    if (target.kind === 'switch' && i.kind === 'switch' && i.switch?.slug === target.slug) return i.id
  }
  return null
}
