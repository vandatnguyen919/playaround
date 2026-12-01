import { useMemo, type ReactNode } from 'react'
import type { Build } from '../api/builds.ts'
import { usePartNames } from '../builder/usePartNames.ts'
import { AuthorLink } from './LikeParts.tsx'
import { CollectButton } from './CollectionParts.tsx'
import { ListProblem, LoadMore, type Listed } from './ProfileLists.tsx'
import { EmptyPanel, ProfileBuild } from './ProfileSections.tsx'
import './likes.css'

// US-21: the Liked tab (ProfileDesktop, ProfileMobile). Builds they liked,
// newest like first, each card with a Liked sticker and its author.

export function LikedPanel({ list, onMore, empty }: { list: Listed<Build>; onMore: () => void; empty: { title: string; body: string; action?: ReactNode } }) {
  const builds = useMemo(() => (list.state === 'ready' ? list.data : []), [list])
  const names = usePartNames(builds)
  return (
    <>
      <ListProblem list={list} />
      {list.state === 'ready' && builds.length === 0 ? (
        <EmptyPanel title={empty.title} body={empty.body} action={empty.action} />
      ) : (
        <div className="pv-grid">
          {builds.map((b) => (
            <ProfileBuild
              key={b.id}
              build={b}
              names={names}
              own={false}
              pinned={false}
              top={
                <span className="sticker" style={{ background: '#F16B53' }}>
                  Liked
                </span>
              }
              foot={
                <div className="lk-foot">
                  <AuthorLink owner={b.owner} />
                  <CollectButton target={{ kind: 'build', id: b.id }} name={b.name} />
                </div>
              }
            />
          ))}
        </div>
      )}
      <LoadMore list={list} onMore={onMore} label="Load more" />
    </>
  )
}
