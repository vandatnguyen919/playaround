import { useEffect, useMemo, useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router'
import { listMyBuilds, type Build } from '../api/builds.ts'
import { getMe, type Me } from '../api/profile.ts'
import { toApiProblem } from '../api/problem.ts'
import Toast, { type Notice } from '../admin/Toast.tsx'
import { forgetSaved } from '../builder/buildState.ts'
import { usePartNames } from '../builder/usePartNames.ts'
import ProfileHeader from './ProfileHeader.tsx'
import {
  BadgeList,
  DailyDriverCard,
  EmptyPanel,
  ProfileBuild,
  ProfileTabBar,
  SoundSignatureCard,
  StatTiles,
  TabPanel,
} from './ProfileSections.tsx'
import { joinedLabel } from './profileForm.ts'
import { ActivityPanel, CollectionsPanel, useUserActivity, useUserCollections, useUserLikes } from './ProfileLists.tsx'
import { LikedPanel } from './LikedPanel.tsx'
import { PeopleDialog } from './FollowParts.tsx'
import { CollectButton } from './CollectionParts.tsx'
import './likes.css'
import type { TabKey } from './profileView.ts'
import './profile.css'

// My profile (US-24 header, US-16 the rest), from ProfileDesktop and
// ProfileMobile: header with Edit profile and Share profile, the five stats,
// sound signature, daily driver on a playable keyboard, badges, and the tabs.
// Builds lists every build, public and private (BLD-01); Collections and
// Activity read SOC-04 and SOC-06 (US-17); Liked fills in with US-21. Loading draws the
// skeletons; a new member sees each section's empty state.

const SAVED: Notice = { kind: 'success', title: 'Profile saved', body: 'Your changes are live on your profile.' }
const TABS: TabKey[] = ['builds', 'liked', 'collections', 'activity']

export function publicProfileUrl(username: string): string {
  return `${window.location.origin}/keylab/u/${encodeURIComponent(username)}`
}

export default function MyProfilePage() {
  const location = useLocation()
  const navigate = useNavigate()
  const [me, setMe] = useState<Me | null>(null)
  const [builds, setBuilds] = useState<Build[] | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [tab, setTab] = useState<TabKey>('builds')
  const [people, setPeople] = useState<'followers' | 'following' | null>(null)
  const [notice, setNotice] = useState<Notice | null>(() =>
    (location.state as { saved?: boolean } | null)?.saved ? SAVED : null,
  )

  useEffect(() => {
    document.title = 'Your profile · KeyLab'
  }, [])

  // The toast shows once: a reload or Back does not bring it again.
  useEffect(() => {
    if ((location.state as { saved?: boolean } | null)?.saved) {
      navigate(location.pathname, { replace: true, state: null })
    }
  }, [location, navigate])

  useEffect(() => {
    getMe()
      .then(({ me: loaded }) => setMe(loaded))
      .catch((failure: unknown) => setError(toApiProblem(failure).userMessage))
    listMyBuilds({ page_size: 100 })
      .then((page) => setBuilds(page.data))
      .catch(() => setBuilds([]))
  }, [])

  const collections = useUserCollections(me?.username ?? '', !!me && tab === 'collections')
  const activity = useUserActivity(me?.username ?? '', !!me && tab === 'activity')
  const likes = useUserLikes(me?.username ?? '', !!me && tab === 'liked')
  const dailyDriver = (me?.dailyDriver as Build | null | undefined) ?? null
  const named = useMemo(() => [...(builds ?? []), ...(dailyDriver ? [dailyDriver] : [])], [builds, dailyDriver])
  const names = usePartNames(named)

  async function share() {
    if (!me) return
    const url = publicProfileUrl(me.username)
    try {
      await navigator.clipboard.writeText(url)
      setNotice({ kind: 'success', title: 'Link copied', body: 'Anyone with it can see your public profile.' })
    } catch {
      setNotice({ kind: 'info', title: 'Your profile link', body: url })
    }
  }

  if (error) {
    return (
      <div className="pf">
        <p className="ep-alert" role="alert">
          Your profile could not be loaded. {error}
        </p>
      </div>
    )
  }

  if (!me) {
    return (
      <div className="pf pv" role="status" aria-label="Loading profile">
        <div className="ph" aria-busy="true">
          <div className="ep-skel" style={{ width: 128, height: 128 }} />
          <div className="ph-main">
            <div className="ep-skel" style={{ width: 280, height: 40 }} />
            <div className="ep-skel" style={{ width: 160, height: 18 }} />
            <div className="ep-skel" style={{ width: 360, maxWidth: '100%', height: 18 }} />
          </div>
        </div>
        <StatTiles loading />
        <div className="pv-row">
          <div className="ep-skel pv-skel-sig" />
          <div className="ep-skel pv-skel-dd" />
        </div>
        <div className="ep-skel" style={{ height: 50 }} />
      </div>
    )
  }

  const pinned = dailyDriver?.id
  const count = me.stats?.builds
  return (
    <div className="pf pv">
      <section className="mp-head" aria-label="Profile">
        <ProfileHeader
          person={{
            displayName: me.displayName,
            handle: `@${me.username}`,
            plan: me.plan === 'pro' ? 'pro' : 'free',
            bio: me.bio ?? '',
            location: me.location ?? '',
            joined: joinedLabel(me.joinedAt),
            initials: me.initials ?? '?',
            avatarColor: me.avatarColor ?? '#FFD24D',
            avatar: me.avatarUrl ? { src: me.avatarUrl } : null,
          }}
          actions={
            <>
              <Link className="kc" to="/keylab/profile/edit">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="3" strokeLinecap="square" aria-hidden="true">
                  <path d="M4 20h4L19 9l-4-4L4 16z" />
                </svg>
                Edit profile
              </Link>
              <button type="button" className="kc" onClick={share}>
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="3" strokeLinecap="square" aria-hidden="true">
                  <path d="M12 15V3M7 8l5-5 5 5M4 15v6h16v-6" />
                </svg>
                Share profile
              </button>
            </>
          }
        />
      </section>

      <StatTiles stats={me.stats} onOpen={setPeople} />
      <div className="pv-row">
        <SoundSignatureCard sig={me.soundSignature} own />
        <DailyDriverCard build={dailyDriver} names={names} own />
      </div>
      <BadgeList badges={me.badges} own />

      <section aria-label="Profile content" className="pv-content">
        <ProfileTabBar
          tabs={TABS.map((key) => ({
            key,
            count: key === 'builds' && typeof count === 'number' ? String(count) : undefined,
            locked: key === 'collections' && me.collectionsLocked === true,
          }))}
          active={tab}
          onChange={setTab}
        />
        {tab === 'builds' && (
          <TabPanel tab="builds">
            {builds && builds.length === 0 ? (
              <EmptyPanel
                title="No builds yet"
                body="Pick a switch, hear it, then save your first keyboard. It shows up here and on your public profile."
                action={
                  <Link className="kc primary" to="/keylab" onClick={forgetSaved}>
                    Start a build
                  </Link>
                }
              />
            ) : (
              <div className="pv-grid">
                {(builds ?? []).map((b) => (
                  <ProfileBuild
                    key={b.id}
                    build={b}
                    names={names}
                    own
                    pinned={b.id === pinned}
                    foot={
                      <div className="lk-foot">
                        <span />
                        <CollectButton target={{ kind: 'build', id: b.id }} name={b.name} notify={setNotice} />
                      </div>
                    }
                  />
                ))}
                {builds && (
                  <Link className="newb" to="/keylab" onClick={forgetSaved}>
                    <span className="plus">
                      <svg width="30" height="30" viewBox="0 0 24 24" fill="none" stroke="#000" strokeWidth="3.2" strokeLinecap="square" aria-hidden="true">
                        <path d="M12 4v16M4 12h16" />
                      </svg>
                    </span>
                    <span className="newb-t">New build</span>
                    <span className="sub">Pick a switch, hear it, save it.</span>
                  </Link>
                )}
              </div>
            )}
          </TabPanel>
        )}
        {tab === 'liked' && (
          <TabPanel tab="liked">
            <LikedPanel
              list={likes.list}
              onMore={likes.loadMore}
              empty={{
                title: 'Nothing liked yet',
                body: 'Tap the heart on any community build and it lands here.',
                action: (
                  <Link className="kc" to="/keylab/home#community">
                    Browse community builds
                  </Link>
                ),
              }}
            />
          </TabPanel>
        )}
        {tab === 'collections' && (
          <TabPanel tab="collections">
            <CollectionsPanel
              list={collections.list}
              own
              owner={{ notify: setNotice, replace: collections.replace }}
              emptyText="No collections yet. Group builds and switches into folders like “Office quiet”."
            />
          </TabPanel>
        )}
        {tab === 'activity' && (
          <TabPanel tab="activity">
            <ActivityPanel list={activity.list} onMore={activity.loadMore} own />
          </TabPanel>
        )}
      </section>
      {people && <PeopleDialog username={me.username} which={people} onClose={() => setPeople(null)} />}
      {notice && <Toast notice={notice} onDismiss={() => setNotice(null)} />}
    </div>
  )
}
