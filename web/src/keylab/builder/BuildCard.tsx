import { forwardRef } from 'react'
import type { Build } from '../api/builds.ts'
import Keyboard, { type KeyboardHandle } from './Keyboard.tsx'
import { caseLook } from './caseParts.ts'
import { keyColors, type Profile } from './keycaps.ts'
import { caseLine, keycapsLine, layoutLabel, modNames, stemColor, switchName, switchType, type PartNames } from './savedBuild.ts'
import './buildCard.css'

// BuildCard.dc.html, summary variant: the build on its keyboard preview, its
// name and layout, and the switch, mods, keycaps and case. On My builds the
// preview is drawn only; the shared build page (US-09) passes `onStroke`, so
// its keys play the build's sound recipe.

const silent = () => undefined

type Props = {
  build: Build
  names: PartNames
  keyboardWidth: number
  /** Makes the preview playable: each key press and release calls it. */
  onStroke?: (stroke: 'press' | 'release') => void
  /** Also listen to the computer's keyboard (one card per page at most). */
  typing?: boolean
}

const BuildCard = forwardRef<KeyboardHandle, Props>(function BuildCard({ build, names, keyboardWidth, onStroke, typing }, ref) {
  const set = names.keycapSets.find((s) => s.slug === build.keycaps?.set)
  const mods = modNames(build, names)
  return (
    <article className="bc" data-testid="build-card">
      <div className={onStroke ? 'bc-stage playable' : 'bc-stage'} aria-hidden={onStroke ? undefined : true}>
        <Keyboard
          ref={ref}
          width={keyboardWidth}
          onStroke={onStroke ?? silent}
          typing={typing}
          colors={set ? keyColors(set.colors) : undefined}
          profile={build.keycaps?.profile as Profile | undefined}
          {...caseLook(build.case)}
          layout={build.layout}
        />
      </div>
      <div className="bc-head">
        <h3 className="bc-name">{build.name}</h3>
        <span className="mono bc-layout">{layoutLabel(build.layout)}</span>
      </div>
      <dl className="bc-specs">
        <dt>Switch</dt>
        <dd className="bc-switch">
          <span aria-hidden="true" className="bc-stem" style={{ background: stemColor(build, names) }} />
          <span className="bc-sw">{switchName(build, names)}</span>
          <span className="mono bc-type">{switchType(build, names)}</span>
        </dd>
        <dt>Mods</dt>
        <dd className="bc-mods">
          {mods.length === 0 ? <span className="mono">None</span> : mods.map((m) => <span key={m} className="bc-mod">{m}</span>)}
        </dd>
        <dt>Keycaps</dt>
        <dd className="mono">{keycapsLine(build, names)}</dd>
        <dt>Case</dt>
        <dd className="mono">{caseLine(build, names)}</dd>
      </dl>
    </article>
  )
})

export default BuildCard
