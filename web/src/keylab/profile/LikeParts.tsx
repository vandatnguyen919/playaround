import { useState } from 'react'
import { Link } from 'react-router'
import type { Build } from '../api/builds.ts'
import { likeBuild, unlikeBuild } from '../api/people.ts'
import { SIGN_IN_URL, toApiProblem } from '../api/problem.ts'
import type { Notice } from '../admin/Toast.tsx'
import { toggledLike } from './likes.ts'

// US-21: the heart on a community build card (MktLanding) and the author
// link under it. The heart flips at once and goes back if the call fails;
// guests are sent to sign in.

export function HeartIcon({ on }: { on: boolean }) {
  return (
    <svg width="14" height="14" viewBox="0 0 24 24" fill={on ? '#F16B53' : '#fff'} stroke="#000" strokeWidth="2.5" aria-hidden="true">
      <path d="M12 20s-7-4.4-7-10a4 4 0 0 1 7-2.6A4 4 0 0 1 19 10c0 5.6-7 10-7 10z" />
    </svg>
  )
}

export function LikeButton({
  build,
  signedIn,
  onBuild,
  notify,
}: {
  build: Build
  signedIn: boolean
  onBuild: (build: Build) => void
  notify?: (n: Notice) => void
}) {
  const [busy, setBusy] = useState(false)
  const count = build.likeCount ?? 0
  if (!signedIn) {
    return (
      <a className="kc sm" href={SIGN_IN_URL} aria-label={`Sign in to like ${build.name}, ${count} likes`}>
        <HeartIcon on={false} />
        <span className="mono lk-n">{count}</span>
      </a>
    )
  }
  const liked = build.liked === true
  const toggle = async () => {
    setBusy(true)
    onBuild(toggledLike(build))
    try {
      if (liked) await unlikeBuild(build.id)
      else await likeBuild(build.id)
    } catch (e) {
      onBuild(build)
      notify?.({ kind: 'error', title: 'That didn’t work', body: toApiProblem(e).userMessage })
    } finally {
      setBusy(false)
    }
  }
  return (
    <button
      type="button"
      className="kc sm"
      aria-pressed={liked}
      aria-label={liked ? `Unlike ${build.name}, ${count} likes` : `Like ${build.name}, ${count} likes`}
      onClick={toggle}
      disabled={busy}
      data-testid="like"
    >
      <HeartIcon on={liked} />
      <span className="mono lk-n">{count}</span>
    </button>
  )
}

/** The author under a card: avatar or initials, then their name, to the public profile. */
export function AuthorLink({ owner }: { owner: Build['owner'] }) {
  return (
    <Link className="lk-au" to={`/keylab/u/${owner.username}`} data-testid="build-author">
      <span
        aria-hidden="true"
        className="lk-av"
        style={owner.avatarUrl ? { backgroundImage: `url("${owner.avatarUrl}")`, backgroundSize: 'cover' } : { background: owner.avatarColor ?? '#FFD24D' }}
      >
        {owner.avatarUrl ? null : owner.initials}
      </span>
      {owner.displayName ?? owner.username}
    </Link>
  )
}
