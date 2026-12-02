import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { Link, useParams } from 'react-router'
import { getBuild, type Build } from '../api/builds.ts'
import { getSoundRecipe, type SoundRecipe } from '../api/parts.ts'
import { toApiProblem, type ApiProblem } from '../api/problem.ts'
import BuildCard from '../builder/BuildCard.tsx'
import type { KeyboardHandle } from '../builder/Keyboard.tsx'
import { playStroke, preload } from '../builder/recipePlayer.ts'
import { recipeQueryOf } from '../builder/savedBuild.ts'
import { usePartNames } from '../builder/usePartNames.ts'
import { CopyBuildButton } from '../profile/CopyBuildButton.tsx'
import './sharedBuild.css'

// A build's link (US-09): /keylab/b/:id, open to guests. BLD-03 answers a
// public build for anyone and a private one for its owner only; everything
// else is 404, said the same way, so a private build never shows it exists.
// The card is BuildCard.dc.html's summary variant with a playable preview:
// each key plays the build's sound recipe (BLD-10). The gateway puts the
// link preview tags (title, share image) into the HTML (SharedBuildPreview).

type Loaded = { state: 'loading' } | { state: 'error'; problem: ApiProblem } | { state: 'ready'; build: Build }

function useSharedBuild(id: string): Loaded {
  const [held, setHeld] = useState<{ id: string; loaded: Loaded }>({ id: '', loaded: { state: 'loading' } })
  useEffect(() => {
    let active = true
    getBuild(id)
      .then((build) => active && setHeld({ id, loaded: { state: 'ready', build } }))
      .catch((error: unknown) => active && setHeld({ id, loaded: { state: 'error', problem: toApiProblem(error) } }))
    return () => {
      active = false
    }
  }, [id])
  return held.id === id ? held.loaded : { state: 'loading' }
}

export default function SharedBuildPage() {
  const { id = '' } = useParams()
  const loaded = useSharedBuild(id)
  const name = loaded.state === 'ready' ? loaded.build.name : null

  useEffect(() => {
    document.title = name ? `${name} · KeyLab` : 'Shared build · KeyLab'
  }, [name])

  if (loaded.state === 'loading') {
    return (
      <section className="sb" aria-busy="true">
        <div className="wrap sb-in">
          <p className="mk-body">Loading build…</p>
        </div>
      </section>
    )
  }
  if (loaded.state === 'error') {
    const missing = loaded.problem.status === 404
    return (
      <section className="sb" aria-labelledby="sb-h">
        <div className="wrap sb-in">
          <div className="sb-intro">
            <h1 id="sb-h" className="sb-h1">
              {missing ? 'Build not found' : 'Something went wrong'}
            </h1>
            <p className="mk-body" role="alert">
              {missing ? 'This build is private, was deleted, or the link is wrong.' : loaded.problem.userMessage}
            </p>
            <div className="sb-ctas">
              <Link className="kc primary" to="/keylab">
                Build your own
              </Link>
              <Link className="kc" to="/keylab/library">
                Switch library
              </Link>
            </div>
          </div>
        </div>
      </section>
    )
  }
  return <SharedBuild build={loaded.build} />
}

function SharedBuild({ build }: { build: Build }) {
  const builds = useMemo(() => [build], [build])
  const names = usePartNames(builds)
  const query = useMemo(() => recipeQueryOf(build), [build])
  const [recipe, setRecipe] = useState<SoundRecipe | null>(null)
  const [error, setError] = useState<string | null>(null)
  const current = useRef<SoundRecipe | null>(null)
  const desk = useRef<KeyboardHandle>(null)
  const phone = useRef<KeyboardHandle>(null)

  // The build's recipe, fetched and its takes preloaded before the first key.
  useEffect(() => {
    if (!query) return
    let active = true
    getSoundRecipe(query)
      .then((r) => {
        preload(r)
        current.current = r
        if (active) setRecipe(r)
      })
      .catch(() => active && setError('This sound could not be played.'))
    return () => {
      active = false
    }
  }, [query])

  const onStroke = useCallback((stroke: 'press' | 'release') => {
    const r = current.current
    if (!r) return
    playStroke(r, stroke).then(
      () => setError(null),
      () => setError('This sound could not be played.'),
    )
  }, [])

  // "Play a key": the keys are not in the tab order, so this is the way in
  // for a keyboard or screen reader. Whichever preview is on screen plays.
  const playOne = () => {
    const handle = window.matchMedia('(max-width: 767px)').matches ? phone.current : desk.current
    handle?.ping()
  }

  return (
    <section className="sb" aria-labelledby="sb-h">
      <div className="wrap sb-in">
        <div className="sb-intro">
          <span className="sticker sb-tag">Shared build</span>
          <h1 id="sb-h" className="sb-h1">
            Hear {build.name}
          </h1>
          <p className="mk-body sb-lede">
            Press any key on your keyboard, or tap the keys on the board. Every key plays this build's switch, mods, keycaps
            and case.
          </p>
          <div className="sb-sound">
            <span className="lbl">Sound</span>
            <span className="sticker sb-word" data-testid="meter-word">
              {recipe?.meter.word ?? '…'}
            </span>
          </div>
          <div className="sb-ctas">
            <button type="button" className="kc primary" onClick={playOne} disabled={!recipe}>
              Play a key
            </button>
            <Link className="kc" to="/keylab">
              Build your own
            </Link>
            {build.owner.username !== 'me' && <CopyBuildButton build={build} names={names} big />}
          </div>
          {(error || !query) && (
            <p className="sb-error" role="alert">
              {error ?? 'This build has no switch to play.'}
            </p>
          )}
        </div>
        <div className="sb-card desk">
          <BuildCard ref={desk} build={build} names={names} keyboardWidth={520} onStroke={onStroke} typing />
        </div>
        <div className="sb-card phone">
          <BuildCard ref={phone} build={build} names={names} keyboardWidth={300} onStroke={onStroke} />
        </div>
      </div>
    </section>
  )
}
