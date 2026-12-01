import { Link } from 'react-router'
import type { Build } from '../api/builds.ts'
import { layoutLabel, stemColor, switchName, tileColor, type PartNames } from '../builder/savedBuild.ts'
import { TAB_ROWS, type TabKey, type Tabs } from './profileForm.ts'

// Edit profile's Daily driver and Public tabs cards (US-26), from
// EditProfileDesktop: one tile per build, private ones shown but locked;
// one switch per tab.

type DailyDriverProps = {
  builds: Build[] | null
  names: PartNames
  pinned: string | null
  error: string | null
  onPin: (id: string | null) => void
  onLocked: (build: Build) => void
}

export function DailyDriverCard({ builds, names, pinned, error, onPin, onLocked }: DailyDriverProps) {
  return (
    <section aria-labelledby="dd-h" className="card ep-card">
      <div className="ep-card-head">
        <h2 id="dd-h" className="h2">
          Daily driver
        </h2>
        <p className="sub">The build pinned at the top of your profile. Visitors can type on it.</p>
      </div>
      {builds === null ? (
        <div className="ep-tiles" aria-busy="true" aria-label="Loading your builds">
          <div className="ep-skel" style={{ height: 62 }} />
          <div className="ep-skel" style={{ height: 62 }} />
        </div>
      ) : builds.length === 0 ? (
        <p className="sub">
          No builds yet. <Link className="tl" to="/keylab">Start a build</Link>, make it public, then pin it here.
        </p>
      ) : (
        <div role="radiogroup" aria-labelledby="dd-h" className="ep-tiles">
          {builds.map((build) => {
            const locked = build.visibility !== 'public'
            const on = build.id === pinned
            const noteId = `dd-${build.id}`
            return (
              <button
                key={build.id}
                type="button"
                role="radio"
                className="tile"
                aria-checked={on}
                aria-disabled={locked}
                aria-describedby={noteId}
                style={{ opacity: locked ? 0.7 : 1 }}
                onClick={() => (locked ? onLocked(build) : onPin(on ? null : build.id))}
              >
                <span aria-hidden="true" className="tile-swatch" style={{ background: tileColor(build, names) }}>
                  <span style={{ background: stemColor(build, names) }} />
                </span>
                <span className="tile-text">
                  <span className="tile-name">{build.name}</span>
                  <span id={noteId} className="mono tile-spec">
                    {locked
                      ? 'PRIVATE BUILD · MAKE IT PUBLIC TO PIN'
                      : `${layoutLabel(build.layout)} · ${switchName(build, names)} · PUBLIC`.toUpperCase()}
                  </span>
                </span>
              </button>
            )
          })}
        </div>
      )}
      {pinned && builds && builds.length > 0 && (
        <p className="hint">Tap the pinned build again to unpin it.</p>
      )}
      {error && (
        <p className="err" role="alert">
          <span>{error}</span>
        </p>
      )}
    </section>
  )
}

export function PublicTabsCard({ tabs, onChange }: { tabs: Tabs; onChange: (key: TabKey, on: boolean) => void }) {
  return (
    <section aria-labelledby="pt-h" className="card ep-card ep-tabs-card">
      <div className="ep-card-head ep-tabs-head">
        <h2 id="pt-h" className="h2">
          Public tabs
        </h2>
        <p className="sub">Choose what visitors see. You always see every tab.</p>
      </div>
      {TAB_ROWS.map((row, i) => (
        <div key={row.key} className={i === TAB_ROWS.length - 1 ? 'srow last' : 'srow'}>
          <div className="srow-text">
            <span className="srow-label" id={`pt-${row.key}`}>
              {row.label}
            </span>
            <span className="srow-desc" id={`pt-${row.key}-d`}>
              {row.desc}
            </span>
          </div>
          <button
            type="button"
            role="switch"
            className="tg"
            aria-checked={tabs[row.key]}
            aria-labelledby={`pt-${row.key}`}
            aria-describedby={`pt-${row.key}-d`}
            onClick={() => onChange(row.key, !tabs[row.key])}
          >
            <span />
          </button>
        </div>
      ))}
    </section>
  )
}
