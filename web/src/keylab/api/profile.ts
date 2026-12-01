import { fillPath, keylab, type Schemas } from './client.ts'

// US-24: ME-01 reads my profile (the header fields until US-16), ME-02 edits
// it with a JSON Merge Patch and If-Match, ME-03 checks a username while it
// is typed. The profile's ETag comes in the response header: the Me schema
// has no version field.

export type Me = Schemas['Me']
export type ProfilePatch = Schemas['ProfilePatch']
export type UsernameAvailability = Schemas['UsernameAvailability']

export type MeWithTag = { me: Me; etag: string }

function etagFrom(headers: unknown): string {
  const value = (headers as Record<string, unknown> | undefined)?.etag
  // "*" still lets the save through when a proxy dropped the header; the
  // server then cannot catch a lost update, which is rarer than no save at all.
  return typeof value === 'string' && value ? value : '*'
}

/** ME-01. The first call makes the profile from the Keycloak name and username. */
export async function getMe(): Promise<MeWithTag> {
  const response = await keylab.get<Me>('/me')
  return { me: response.data, etag: etagFrom(response.headers) }
}

/**
 * ME-02. Rejects with 409 username_taken (an `errors` entry for /username),
 * 422 naming each bad field, or 412 when the profile changed since `etag`.
 */
export async function updateProfile(patch: ProfilePatch, etag: string): Promise<MeWithTag> {
  const response = await keylab.patch<Me>('/me/profile', patch, {
    headers: { 'Content-Type': 'application/merge-patch+json', 'If-Match': etag },
  })
  return { me: response.data, etag: etagFrom(response.headers) }
}

/** ME-03. */
export async function checkUsername(username: string, signal?: AbortSignal): Promise<UsernameAvailability> {
  const response = await keylab.get<UsernameAvailability>(
    fillPath('/usernames/{username}/availability', { username }),
    { signal },
  )
  return response.data
}
