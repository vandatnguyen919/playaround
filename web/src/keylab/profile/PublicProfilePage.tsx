import { useEffect, useMemo, useState } from 'react'
import { Link, useParams } from 'react-router'
import type { Build } from '../api/builds.ts'
import { getUser, type PublicProfile } from '../api/people.ts'
import { toApiProblem, type ApiProblem } from '../api/problem.ts'
import { useHealth } from '../api/useHealth.ts'
import { FollowButton, PeopleDialog } from './FollowParts.tsx'
import Toast, { type Notice } from '../admin/Toast.tsx'
import { usePartNames } from '../builder/usePartNames.ts'
import ProfileHeader from './ProfileHeader.tsx'
import { ActivityPanel, CollectionsPanel, ListProblem, LoadMore, useUserActivity, useUserBuilds, useUserCollections, useUserLikes } from './ProfileLists.tsx'
import { LikedPanel } from './LikedPanel.tsx'
import { CollectButton } from './CollectionParts.tsx'
import { CopyBuildButton } from './CopyBuildButton.tsx'
import { ProfileMenu } from './ReportBlock.tsx'
import { BadgeList, DailyDriverCard, EmptyPanel, ProfileBuild, ProfileTabBar, SoundSignatureCard, StatTiles, TabPanel } from './ProfileSections.tsx'
import { joinedLabel } from './profileForm.ts'
import type { TabKey } from './profileView.ts'
import './profile.css'
import './likes.css'

// Someone's public profile (US-17), /keylab/u/:username, from
// PublicProfileDesktop and PublicProfileMobile: their header, stats, sound
// signature, daily driver, badges, and the tabs they keep public (a hidden
// Liked tab gets a note). A private profile shows its header and the private
// card; an unknown username the not-found card. Guests are welcome.
// Follow (US-18) sits in the header; the Followers and Following tiles open
// the lists.

type Loaded = { state: 'loading' } | { state: 'error'; problem: ApiProblem } | { state: 'ready'; user: PublicProfile }

function useUser(username: string): [Loaded, (user: PublicProfile) => void] {
  const [held, setHeld] = useState<{ username: string; loaded: Loaded } | null>(null)
  useEffect(() => {
    let live = true
    getUser(username).then(
      (user) => live && setHeld({ username, loaded: { state: 'ready', user } }),
      (e: unknown) => live && setHeld({ username, loaded: { state: 'error', problem: toApiProblem(e) } }),
    )
    return () => {
      live = false
    }
  }, [username])
  const loaded = held?.username === username ? held.loaded : { state: 'loading' as const }
  return [loaded, (user) => setHeld({ username, loaded: { state: 'ready', user } })]
}

function LockIcon() {
  return (
    <svg width="36" height="36" viewBox="0 0 24 24" fill="none" stroke="#000" strokeWidth="2.6" aria-hidden="true">
      <rect x="5" y="11" width="14" height="10" />
      <path d="M8 11V7a4 4 0 0 1 8 0v4" />
    </svg>
  )
}

export default function PublicProfilePage() {
  const { username = '' } = useParams()
  const [loaded, setUser] = useUser(username)
  const [notice, setNotice] = useState<Notice | null>(null)
  const name = loaded.state === 'ready' ? loaded.user.displayName : null

  useEffect(() => {
    document.title = name ? `${name} · KeyLab` : 'Profile · KeyLab'
  }, [name])

  if (loaded.state === 'loading') {
    return (
      <div className="pf pv" role="status" aria-label="Loading profile">
        <div className="ph" aria-busy="true">
          <div className="ep-skel" style={{ width: 128, height: 128 }} />
          <div className="ph-main">
            <div className="ep-skel" style={{ width: 280, height: 40 }} />
            <div className="ep-skel" style={{ width: 160, height: 18 }} />
          </div>
        </div>
        <StatTiles loading />
        <div className="pv-row">
          <div className="ep-skel pv-skel-sig" />
          <div className="ep-skel pv-skel-dd" />
        </div>
      </div>
    )
  }

  if (loaded.state === 'error') {
    const missing = loaded.problem.status === 404
    return (
      <div className="pf pv">
        <div className="card pv-state" data-testid={missing ? 'profile-not-found' : 'profile-error'}>
          <span aria-hidden="true" className="pv-state-ic sky">
            ?
          </span>
          <h1 className="h2">{missing ? 'User not found' : 'Something went wrong'}</h1>
          <p className="sub">
            {missing
              ? `There’s no one at @${username}. They may have changed their username or deleted their account.`
              : loaded.problem.userMessage}
          </p>
          <div className="pv-state-ctas">
            <Link className="kc primary" to="/keylab/home#community">
              Browse community builds
            </Link>
            <Link className="kc" to="/keylab/profile">
              Back to my profile
            </Link>
          </div>
        </div>
      </div>
    )
  }

  return (
    <Profile user={loaded.user} onUser={setUser} notice={notice} notify={setNotice} />
  )
}

function Profile({
  user,
  onUser,
  notice,
  notify,
}: {
  user: PublicProfile
  onUser: (user: PublicProfile) => void
  notice: Notice | null
  notify: (n: Notice | null) => void
}) {
  const health = useHealth()
  const signedIn = health.state === 'ok' && !!health.health.authenticated
  const [people, setPeople] = useState<'followers' | 'following' | null>(null)
  const handle = `@${user.username}`
  const tabsShown = useMemo<TabKey[]>(() => {
    const t = user.publicTabs ?? { builds: true, liked: true, collections: true, activity: true }
    return (['builds', 'liked', 'collections', 'activity'] as TabKey[]).filter((k) => t[k] !== false)
  }, [user.publicTabs])
  const [tab, setTab] = useState<TabKey>(tabsShown[0] ?? 'builds')
  const active = tabsShown.includes(tab) ? tab : (tabsShown[0] ?? 'builds')
  const restricted = user.restricted

  const builds = useUserBuilds(user.username, !restricted && active === 'builds')
  const likes = useUserLikes(user.username, !restricted && active === 'liked')
  const collections = useUserCollections(user.username, !restricted && active === 'collections')
  const activity = useUserActivity(user.username, !restricted && active === 'activity')

  const dailyDriver = (user.dailyDriver as Build | null | undefined) ?? null
  const buildList = builds.list
  const listed = useMemo(() => (buildList.state === 'ready' ? buildList.data : []), [buildList])
  const named = useMemo(() => [...listed, ...(dailyDriver ? [dailyDriver] : [])], [listed, dailyDriver])
  const names = usePartNames(named)

  return (
    <div className="pf pv">
      <section className="mp-head" aria-label="Profile">
        <ProfileHeader
          person={{
            displayName: user.displayName,
            handle,
            plan: user.plan === 'pro' ? 'pro' : 'free',
            bio: user.bio ?? '',
            location: user.location ?? '',
            joined: joinedLabel(user.joinedAt),
            initials: user.initials ?? '?',
            avatarColor: user.avatarColor ?? '#FFD24D',
            avatar: user.avatarUrl ? { src: user.avatarUrl } : null,
          }}
          badges={
            <>
              {user.followsYou && <span className="sticker pv-follows-you">Follows you</span>}
              {restricted && <span className="sticker pv-private-tag">Private</span>}
            </>
          }
          actions={
            user.self ? (
              <Link className="kc" to="/keylab/profile/edit">
                Edit profile
              </Link>
            ) : (
              <>
                {!user.blocked && <FollowButton user={user} signedIn={signedIn} onUser={onUser} notify={notify} />}
                {!restricted && dailyDriver && user.allowTrySetup !== false && (
                  <Link className="kc coral" to={`/keylab/playground?build=${dailyDriver.id}`} data-testid="try-setup-head">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true">
                      <path d="M6 4v16l14-8z" />
                    </svg>
                    Try their setup
                  </Link>
                )}
                {signedIn && <ProfileMenu user={user} onUser={onUser} notify={notify} />}
              </>
            )
          }
        />
      </section>

      {restricted ? (
        <div className="card pv-state sand" data-testid="profile-private">
          <span aria-hidden="true" className="pv-state-ic">
            <LockIcon />
          </span>
          <h2 className="h2">This profile is private</h2>
          <p className="sub">
            Only people {handle} approves can see their builds, collections and activity. Send a follow request with the button above.
          </p>
        </div>
      ) : (
        <>
          <StatTiles stats={user.stats} onOpen={setPeople} />
          <div className="pv-row">
            <SoundSignatureCard sig={user.soundSignature} own={false} />
            <DailyDriverCard
              build={dailyDriver}
              names={names}
              own={false}
              extra={
                dailyDriver && user.allowTrySetup !== false ? (
                  <Link className="kc primary pv-try" to={`/keylab/playground?build=${dailyDriver.id}`} data-testid="try-setup">
                    Try their setup
                  </Link>
                ) : null
              }
            />
          </div>
          <BadgeList badges={user.badges} own={false} />
          <section aria-label="Profile content" className="pv-content">
            {tabsShown.length > 0 && (
              <ProfileTabBar
                tabs={tabsShown.map((key) => ({ key, count: key === 'builds' && typeof user.stats?.builds === 'number' ? String(user.stats.builds) : undefined }))}
                active={active}
                onChange={setTab}
              />
            )}
            {user.publicTabs?.liked === false && <p className="mono pv-hidden-note">{`${handle} keeps their liked builds private`.toUpperCase()}</p>}
            {active === 'builds' && tabsShown.includes('builds') && (
              <TabPanel tab="builds">
                <ListProblem list={builds.list} />
                {builds.list.state === 'ready' && builds.list.data.length === 0 ? (
                  <EmptyPanel title="No public builds" body={`${handle} hasn’t shared a build yet.`} />
                ) : (
                  <div className="pv-grid">
                    {listed.map((b) => (
                      <ProfileBuild
                        key={b.id}
                        build={b}
                        names={names}
                        own={false}
                        pinned={b.id === dailyDriver?.id}
                        foot={
                          <div className="lk-foot">
                            {user.self ? <span /> : <CopyBuildButton build={b} names={names} notify={notify} />}
                            <CollectButton target={{ kind: 'build', id: b.id }} name={b.name} notify={notify} />
                          </div>
                        }
                      />
                    ))}
                  </div>
                )}
                <LoadMore list={builds.list} onMore={builds.loadMore} label="Load more builds" />
              </TabPanel>
            )}
            {active === 'liked' && tabsShown.includes('liked') && (
              <TabPanel tab="liked">
                <LikedPanel list={likes.list} onMore={likes.loadMore} empty={{ title: 'Nothing liked yet', body: `Builds ${handle} likes show up here.` }} />
              </TabPanel>
            )}
            {active === 'collections' && tabsShown.includes('collections') && (
              <TabPanel tab="collections">
                <CollectionsPanel list={collections.list} own={false} emptyText={`${handle} has no public collections yet.`} />
              </TabPanel>
            )}
            {active === 'activity' && tabsShown.includes('activity') && (
              <TabPanel tab="activity">
                <ActivityPanel list={activity.list} onMore={activity.loadMore} own={false} />
              </TabPanel>
            )}
          </section>
        </>
      )}
      {people && <PeopleDialog username={user.username} which={people} onClose={() => setPeople(null)} />}
      {notice && <Toast notice={notice} onDismiss={() => notify(null)} />}
    </div>
  )
}
