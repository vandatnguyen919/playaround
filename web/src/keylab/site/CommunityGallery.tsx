import { useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router'
import type { Build } from '../api/builds.ts'
import { listCommunityBuilds } from '../api/people.ts'
import { useHealth } from '../api/useHealth.ts'
import { AuthorLink, LikeButton } from '../profile/LikeParts.tsx'
import { CollectButton } from '../profile/CollectionParts.tsx'
import '../profile/likes.css'
import { toApiProblem, type ApiProblem } from '../api/problem.ts'
import BuildCard from '../builder/BuildCard.tsx'
import { usePartNames } from '../builder/usePartNames.ts'
import { galleryOf } from './gallery.ts'

// "Built by the community" on the landing page (MktLanding, US-20): the
// featured slots in order, topped up with the most liked builds to six. Each
// card links its author's public profile. SOC-11 already leaves out hidden
// and suspended authors. The heart likes the build (US-21).

const SHOWN = 6

type Gallery = { state: 'loading' } | { state: 'error'; problem: ApiProblem } | { state: 'ready'; builds: Build[] }

function useGallery(): [Gallery, (build: Build) => void] {
  const [gallery, setGallery] = useState<Gallery>({ state: 'loading' })
  useEffect(() => {
    let active = true
    Promise.all([listCommunityBuilds('featured'), listCommunityBuilds('popular', { page_size: SHOWN })])
      .then(([featured, popular]) => active && setGallery({ state: 'ready', builds: galleryOf(featured.data, popular.data, SHOWN) }))
      .catch((error: unknown) => active && setGallery({ state: 'error', problem: toApiProblem(error) }))
    return () => {
      active = false
    }
  }, [])
  const replace = (build: Build) =>
    setGallery((now) => (now.state === 'ready' ? { state: 'ready', builds: now.builds.map((b) => (b.id === build.id ? build : b)) } : now))
  return [gallery, replace]
}

export default function CommunityGallery() {
  const [gallery, replace] = useGallery()
  const health = useHealth()
  const signedIn = health.state === 'ok' && !!health.health.authenticated
  const builds = useMemo(() => (gallery.state === 'ready' ? gallery.builds : []), [gallery])
  const names = usePartNames(builds)

  return (
    <section id="community" aria-labelledby="com-h" className="ld-sec">
      <div className="wrap ld-sec-in">
        <div className="ld-sec-head">
          <h2 id="com-h" className="ld-h2">
            BUILT BY THE COMMUNITY
          </h2>
          <Link className="kc" to="/keylab/builds">
            Share your build
          </Link>
        </div>
        {gallery.state === 'error' && (
          <p className="ld-body" role="alert">
            {gallery.problem.userMessage}
          </p>
        )}
        {gallery.state === 'ready' && builds.length === 0 && <p className="ld-body">No shared builds yet. Be the first.</p>}
        <ul className="ld-gal" aria-busy={gallery.state === 'loading' || undefined}>
          {gallery.state === 'loading' &&
            Array.from({ length: SHOWN }, (_, i) => (
              <li key={i} className="ld-gal-item">
                <span className="ep-skel ld-gal-skel" />
              </li>
            ))}
          {builds.map((b) => (
            <li key={b.id} className="ld-gal-item" data-testid="gallery-build">
              <Link to={`/keylab/b/${b.id}`} className="ld-gal-card" aria-label={`Open ${b.name}`}>
                <BuildCard build={b} names={names} keyboardWidth={330} />
              </Link>
              <div className="ld-gal-foot">
                <AuthorLink owner={b.owner} />
                <span className="ld-gal-acts">
                  <CollectButton target={{ kind: 'build', id: b.id }} name={b.name} />
                  <LikeButton build={b} signedIn={signedIn} onBuild={replace} />
                </span>
              </div>
            </li>
          ))}
        </ul>
      </div>
    </section>
  )
}
