import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { follow, listPeople, unfollow, type PublicProfile, type UserRef } from '../api/people.ts'
import { SIGN_IN_URL, toApiProblem } from '../api/problem.ts'
import type { Notice } from '../admin/Toast.tsx'
import { LoadMore, ListProblem, useProfileList } from './ProfileLists.tsx'

// US-18: Follow on a public profile (PublicProfileDesktop, ProfileStates),
// and the followers and following lists the stat tiles open. A private
// profile gets "Request to follow"; the button then reads Requested. The
// toasts are the design's copy.

function PlusIcon() {
  return (
    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="3.2" strokeLinecap="square" aria-hidden="true">
      <path d="M12 4v16M4 12h16" />
    </svg>
  )
}

function CheckIcon() {
  return (
    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="3.2" strokeLinecap="square" aria-hidden="true">
      <path d="M4 12l5 5L20 6" />
    </svg>
  )
}

/** Follow, Following, Request to follow or Requested; guests go to sign in. */
export function FollowButton({
  user,
  signedIn,
  onUser,
  notify,
}: {
  user: PublicProfile
  signedIn: boolean
  onUser: (user: PublicProfile) => void
  notify: (n: Notice) => void
}) {
  const [busy, setBusy] = useState(false)
  const handle = `@${user.username}`
  const status = user.followStatus ?? (user.following ? 'following' : 'none')
  const priv = user.restricted || status === 'requested'

  if (!signedIn) {
    return (
      <a className="kc pv-follow" href={SIGN_IN_URL}>
        <PlusIcon />
        {user.restricted ? 'Request to follow' : 'Follow'}
      </a>
    )
  }

  const toggle = async () => {
    setBusy(true)
    try {
      if (status === 'none') {
        const now = await follow(user.username)
        const followers = (user.stats?.followers ?? 0) + (now === 'following' ? 1 : 0)
        onUser({ ...user, followStatus: now, following: now === 'following', stats: user.stats ? { ...user.stats, followers } : user.stats })
        notify(
          now === 'requested'
            ? { kind: 'success', title: 'Follow request sent', body: `${handle} will see your request.` }
            : { kind: 'success', title: `You’re following ${handle}`, body: 'Their new builds show up in your feed.' },
        )
      } else {
        await unfollow(user.username)
        const followers = Math.max(0, (user.stats?.followers ?? 0) - (status === 'following' ? 1 : 0))
        onUser({ ...user, followStatus: 'none', following: false, stats: user.stats ? { ...user.stats, followers } : user.stats })
        notify({ kind: 'info', title: status === 'requested' ? 'Request cancelled' : `Unfollowed ${handle}`, body: '' })
      }
    } catch (e) {
      notify({ kind: 'error', title: 'That didn’t work', body: toApiProblem(e).userMessage })
    } finally {
      setBusy(false)
    }
  }

  const label = status === 'following' ? 'Following' : status === 'requested' ? 'Requested' : priv ? 'Request to follow' : 'Follow'
  return (
    <button
      type="button"
      className={status === 'none' ? 'kc pv-follow' : 'kc pv-follow on'}
      aria-pressed={status !== 'none'}
      onClick={toggle}
      disabled={busy}
      data-testid="follow"
    >
      {status === 'none' ? <PlusIcon /> : <CheckIcon />}
      {label}
    </button>
  )
}

/** The followers or following list, a page at a time, over the profile. */
export function PeopleDialog({ username, which, onClose }: { username: string; which: 'followers' | 'following'; onClose: () => void }) {
  const { list, loadMore } = useProfileList<UserRef>(`${which}:${username}`, true, (token) =>
    listPeople(username, which, { page_size: 20, page_token: token }),
  )
  useEffect(() => {
    const onKey = (event: globalThis.KeyboardEvent) => {
      if (event.key === 'Escape') onClose()
    }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [onClose])
  const title = which === 'followers' ? 'Followers' : 'Following'
  return (
    <div className="pv-dialog" role="dialog" aria-modal="true" aria-labelledby="people-h" data-testid="people-dialog">
      <button type="button" className="pv-dialog-back" aria-label="Close" onClick={onClose} tabIndex={-1} />
      <div className="card pv-dialog-body">
        <div className="pv-card-head">
          <h2 id="people-h" className="h2">
            {title}
          </h2>
          <button type="button" className="kc icon pv-dialog-x" aria-label="Close" onClick={onClose} autoFocus>
            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="3" strokeLinecap="square" aria-hidden="true">
              <path d="M6 6l12 12M18 6L6 18" />
            </svg>
          </button>
        </div>
        <ListProblem list={list} />
        {list.state === 'ready' && list.data.length === 0 && (
          <p className="sub">{which === 'followers' ? 'No followers yet.' : 'Not following anyone yet.'}</p>
        )}
        <ul className="pv-people">
          {list.state === 'ready' &&
            list.data.map((u) => (
              <li key={u.username}>
                <Link className="tile pv-person" to={`/keylab/u/${u.username}`} onClick={onClose}>
                  <span
                    aria-hidden="true"
                    className="pv-person-av"
                    style={u.avatarUrl ? { backgroundImage: `url("${u.avatarUrl}")`, backgroundSize: 'cover' } : { background: u.avatarColor ?? '#FFD24D' }}
                  >
                    {u.avatarUrl ? null : u.initials}
                  </span>
                  <span className="pv-col-t">
                    <span className="pv-col-n">{u.displayName ?? u.username}</span>
                    <span className="mono pv-col-s">@{u.username}</span>
                  </span>
                </Link>
              </li>
            ))}
        </ul>
        <LoadMore list={list} onMore={loadMore} label="Load more" />
      </div>
    </div>
  )
}
