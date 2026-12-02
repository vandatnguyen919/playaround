import { useCallback, useEffect, useMemo, useRef, useState, type KeyboardEvent, type ReactNode } from 'react'
import { Link, useNavigate } from 'react-router'
import type { Build } from '../api/builds.ts'
import { getSoundRecipe, type SoundRecipe } from '../api/parts.ts'
import type { Recording } from '../api/switches.ts'
import BuildCard from '../builder/BuildCard.tsx'
import { saveBuild } from '../builder/buildState.ts'
import { caseLook } from '../builder/caseParts.ts'
import Keyboard, { type KeyboardHandle } from '../builder/Keyboard.tsx'
import { keyColors, type Profile } from '../builder/keycaps.ts'
import { playStroke, preload } from '../builder/recipePlayer.ts'
import {
  builderStateOf,
  caseLine,
  keycapsLine,
  modNames,
  recipeQueryOf,
  shortSpec,
  stemColor,
  switchName,
  switchType,
  type PartNames,
} from '../builder/savedBuild.ts'
import { useCardPlayer } from '../catalog/useCardPlayer.ts'
import Waveform from '../catalog/Waveform.tsx'
import {
  badgeViews,
  layoutWord,
  meterTicks,
  positionOf,
  profileWord,
  statTiles,
  TAB_LABEL,
  ZONES,
  type Badge,
  type ProfileStats,
  type SoundSignature,
  type TabKey,
} from './profileView.ts'

// The parts of ProfileDesktop and ProfileMobile under the header, shared by
// My profile (US-16) and a public profile (US-17): stat tiles, sound
// signature, daily driver with a playable keyboard, badges and the tab bar.
// `own` picks the owner's copy ("your builds") over a visitor's.

/** The five tiles; with `onOpen`, Followers and Following are buttons that open their lists (US-18). */
export function StatTiles({
  stats,
  loading = false,
  onOpen,
}: {
  stats?: ProfileStats
  loading?: boolean
  onOpen?: (which: 'followers' | 'following') => void
}) {
  return (
    <section aria-label="Stats" className="pv-stats" aria-busy={loading || undefined}>
      {statTiles(stats).map((t) => {
        const inner = (
          <>
            {loading ? <span className="ep-skel pv-stat-skel" /> : <span className="pv-stat-n mono">{t.value}</span>}
            <span className="lbl pv-stat-l">{t.label}</span>
          </>
        )
        const which = t.key === 'followers' || t.key === 'following' ? t.key : null
        return which && onOpen && !loading ? (
          <button
            key={t.key}
            type="button"
            className="pv-stat pv-stat-btn"
            style={{ borderTopColor: t.accent }}
            onClick={() => onOpen(which)}
            data-testid={`stat-${t.key}`}
            aria-label={`${t.value} ${t.label.toLowerCase()}, show the list`}
          >
            {inner}
          </button>
        ) : (
          <div key={t.key} className="pv-stat" style={{ borderTopColor: t.accent }} data-testid={`stat-${t.key}`}>
            {inner}
          </div>
        )
      })}
    </section>
  )
}

function PlayIcon({ size = 14 }: { size?: number }) {
  return (
    <svg width={size} height={size} viewBox="0 0 24 24" fill="currentColor" aria-hidden="true">
      <path d="M6 4v16l14-8z" />
    </svg>
  )
}

function PinIcon() {
  return (
    <svg width="11" height="11" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="3" strokeLinecap="square" aria-hidden="true">
      <path d="M9 3h6l-1 6 4 4H6l4-4zM12 13v8" />
    </svg>
  )
}

/** One most-played row: the switch's stock press and release drawn and played. */
function MostPlayedRow({
  rank,
  row,
  player,
}: {
  rank: number
  row: NonNullable<SoundSignature['mostPlayed']>[number]
  player: ReturnType<typeof useCardPlayer>
}) {
  const sw = row.switch
  const [recordings, setRecordings] = useState<Recording[]>([])
  const { sounds } = player
  useEffect(() => {
    if (!sw?.slug) return
    let active = true
    sounds(sw.slug).then(
      (r) => active && setRecordings(r),
      () => undefined,
    )
    return () => {
      active = false
    }
  }, [sw?.slug, sounds])
  if (!sw) return null
  const press = recordings.find((r) => r.variant === 'stock' && r.stroke === 'press')
  const release = recordings.find((r) => r.variant === 'stock' && r.stroke === 'release')
  const plays = row.plays ?? 0
  return (
    <li className="pv-mp">
      <span className="mono pv-mp-rank">{String(rank).padStart(2, '0')}</span>
      <span aria-hidden="true" className="pv-mp-stem" style={{ background: sw.stemColor ?? '#FFD24D' }} />
      <span className="pv-mp-name">
        <Link className="tl" to={`/keylab/library/${sw.slug}`}>
          {sw.name}
        </Link>
        <span className="mono pv-mp-meta">
          {sw.type} · {plays} {plays === 1 ? 'play' : 'plays'}
        </span>
      </span>
      <span className="pv-mp-wave">
        <Waveform press={press} release={release} height={34} labels={false} />
      </span>
      <button
        type="button"
        className="kc icon coral"
        aria-label={`Play ${sw.name}`}
        onClick={() => player.playBoth(sw.slug)}
        disabled={sw.soundStatus !== 'recorded'}
      >
        <PlayIcon />
      </button>
    </li>
  )
}

export function SoundSignatureCard({ sig, own }: { sig: SoundSignature | null | undefined; own: boolean }) {
  const player = useCardPlayer()
  const pos = sig ? positionOf(sig) : 0
  const word = profileWord(sig?.profile)
  return (
    <section aria-labelledby="sig-h" className="card pv-card pv-sig">
      <div className="pv-card-head">
        <h2 id="sig-h" className="h2">
          Sound signature
        </h2>
        {sig && sig.profile && <span className="sticker pv-big-sticker">{word} profile</span>}
      </div>
      {sig ? (
        <>
          <div className="pv-meter-wrap">
            <div
              role="meter"
              aria-label={`Sound signature: ${word}, ${pos} on a scale from deep (0) to bright (100)`}
              aria-valuemin={0}
              aria-valuemax={100}
              aria-valuenow={pos}
              className="pv-meter"
            >
              {meterTicks(pos).map((t, i) => (
                <span key={i} style={{ height: t.height, background: t.color }} />
              ))}
            </div>
            <div aria-hidden="true" className="pv-zones">
              {ZONES.map((z) => (
                <span key={z} className={`mono${z === sig.profile ? ' on' : ''}`}>
                  {z.toUpperCase()}
                </span>
              ))}
            </div>
            <div className="mono pv-ends" aria-hidden="true">
              <span>← DEEP</span>
              <span>BRIGHT →</span>
            </div>
          </div>
          {(sig.mostPlayed?.length ?? 0) > 0 && (
            <div>
              <h3 className="lbl pv-mp-h">Most played</h3>
              <ol className="pv-mp-list">
                {sig.mostPlayed!.map((row, i) => (
                  <MostPlayedRow key={row.switch?.slug ?? i} rank={i + 1} row={row} player={player} />
                ))}
              </ol>
              {player.failed && (
                <p className="err" role="alert">
                  This sound could not be played.
                </p>
              )}
            </div>
          )}
          <div className="pv-layout">
            <svg width="58" height="26" viewBox="0 0 58 26" aria-hidden="true" fill="none" stroke="#000" strokeWidth="2">
              <rect x="1" y="1" width="56" height="24" fill="#FFFDF5" />
              <path
                d="M5 6h4M11 6h4M17 6h4M23 6h4M29 6h4M35 6h4M41 6h4M47 6h6M5 11h6M13 11h4M19 11h4M25 11h4M31 11h4M37 11h4M43 11h10M5 16h7M14 16h4M20 16h4M26 16h4M32 16h4M38 16h4M44 16h9M5 21h5M12 21h28M42 21h4M48 21h5"
                strokeWidth="2.5"
              />
            </svg>
            <span className="pv-layout-t">
              <span className="lbl">Go-to layout</span>
              <span className="pv-layout-note">{own ? 'Most of your builds' : 'Most of their builds'}</span>
            </span>
            <span className="mono pv-layout-v">{layoutWord(sig.layout)}</span>
          </div>
        </>
      ) : (
        <div className="pv-empty-dash">
          <strong>No signature yet</strong>
          <p className="sub">
            {own
              ? 'Play a few switches and KeyLab maps where your ear sits between deep and bright.'
              : 'No public builds yet, so there is nothing to map.'}
          </p>
          {own && (
            <Link className="kc" to="/keylab/switches">
              Explore switches
            </Link>
          )}
        </div>
      )}
    </section>
  )
}

/** The pinned build on a playable keyboard, its parts, Play a sample and Open in builder. */
export function DailyDriverCard({ build, names, own, extra }: { build: Build | null | undefined; names: PartNames; own: boolean; extra?: ReactNode }) {
  const navigate = useNavigate()
  const board = useRef<KeyboardHandle>(null)
  const recipe = useRef<SoundRecipe | null>(null)
  const [ready, setReady] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [width, setWidth] = useState(() =>
    typeof window !== 'undefined' && window.matchMedia?.('(max-width: 767px)').matches ? 300 : 560,
  )
  const query = useMemo(() => (build ? recipeQueryOf(build) : null), [build])

  useEffect(() => {
    const mq = window.matchMedia?.('(max-width: 767px)')
    if (!mq) return
    const on = () => setWidth(mq.matches ? 300 : 560)
    mq.addEventListener('change', on)
    return () => mq.removeEventListener('change', on)
  }, [])

  useEffect(() => {
    if (!query) return
    let active = true
    getSoundRecipe(query)
      .then((r) => {
        preload(r)
        recipe.current = r
        if (active) setReady(true)
      })
      .catch(() => active && setError('This sound could not be played.'))
    return () => {
      active = false
    }
  }, [query])

  const onStroke = useCallback((stroke: 'press' | 'release') => {
    const r = recipe.current
    if (!r) return
    playStroke(r, stroke).then(
      () => setError(null),
      () => setError('This sound could not be played.'),
    )
  }, [])

  const set = build ? names.keycapSets.find((s) => s.slug === build.keycaps?.set) : undefined
  const mods = build ? modNames(build, names) : []
  return (
    <section aria-labelledby="dd-h" className="card pv-card pv-dd">
      <div className="pv-card-head">
        <h2 id="dd-h" className="h2">
          Daily driver
        </h2>
        {build && (
          <>
            <span className="sticker" style={{ background: 'var(--lime, #C6F079)' }}>
              <PinIcon />
              Pinned
            </span>
            <span className="mono pv-dd-name">{build.name}</span>
          </>
        )}
      </div>
      {build ? (
        <>
          <div className="pv-dd-stage">
            <Keyboard
              ref={board}
              width={width}
              onStroke={onStroke}
              colors={set ? keyColors(set.colors) : undefined}
              profile={build.keycaps?.profile as Profile | undefined}
              {...caseLook(build.case)}
              layout={build.layout}
            />
            <p className="mono pv-dd-hint">TAP ANY KEY TO TYPE AND HEAR IT</p>
          </div>
          <div className="pv-dd-foot">
            <dl className="pv-spec">
              <dt>Switch</dt>
              <dd className="pv-spec-sw">
                <span aria-hidden="true" className="pv-spec-stem" style={{ background: stemColor(build, names) }} />
                {switchName(build, names)}
                <span className="mono pv-spec-type">{switchType(build, names)}</span>
              </dd>
              <dt>Mods</dt>
              <dd className="pv-spec-mods">
                {mods.length === 0 ? (
                  <span className="mono">None</span>
                ) : (
                  mods.map((m) => (
                    <span key={m} className="chip">
                      {m}
                    </span>
                  ))
                )}
              </dd>
              <dt>Keycaps</dt>
              <dd className="mono pv-spec-mono">{keycapsLine(build, names)}</dd>
              <dt className="end">Case</dt>
              <dd className="end mono pv-spec-mono">{caseLine(build, names)}</dd>
            </dl>
            <div className="pv-dd-actions">
              <button type="button" className="kc coral" onClick={() => board.current?.ping()} disabled={!ready}>
                <PlayIcon />
                Play a sample
              </button>
              {extra}
              {own && (
                <button
                  type="button"
                  className="kc"
                  onClick={() => {
                    saveBuild(builderStateOf(build, names.mods, own, shortSpec(build, names)))
                    navigate('/keylab')
                  }}
                >
                  Open in builder
                </button>
              )}
            </div>
          </div>
          {error && (
            <p className="err" role="alert">
              {error}
            </p>
          )}
        </>
      ) : (
        <div className="pv-empty-dash sand">
          <strong>No daily driver yet</strong>
          <p className="sub">
            {own ? 'Save a build, then pin it here so visitors can type on your main keyboard.' : 'Nothing pinned yet.'}
          </p>
          {own && (
            <Link className="kc primary" to="/keylab">
              Start a build
            </Link>
          )}
        </div>
      )}
    </section>
  )
}

const BADGE_ICON: Record<string, ReactNode> = {
  'first-build': <path d="M3 7h18v10H3zM6 11h2M10 11h2M14 11h2M8 14h8" />,
  'tried-25': <path d="M12 2.5v7M8.5 6h7M4.5 11h15v9.5h-15z" />,
  'mod-master': <path d="M4 7h9M17 7h3M4 17h3M11 17h9M13 5h4v4h-4zM7 15h4v4H7z" />,
  featured: <path d="M12 3l2.7 5.6 6.1.8-4.4 4.3 1 6.1L12 17l-5.4 2.8 1-6.1-4.4-4.3 6.1-.8z" />,
}

export function BadgeList({ badges, own }: { badges: Badge[] | undefined; own: boolean }) {
  const views = badgeViews(badges, own)
  return (
    <section aria-labelledby="bd-h" className="pv-badges">
      <h2 id="bd-h" className="h2">
        Badges
      </h2>
      {views.length === 0 ? (
        <p className="sub">No badges yet.</p>
      ) : (
        <ul className="pv-badge-list">
          {views.map((b, i) => (
            <li key={b.kind}>
              <span
                className={b.earned ? 'pv-badge' : 'pv-badge locked'}
                style={{ background: b.earned ? b.color : undefined, transform: `rotate(${[-2, 1.5, -1, 2][i % 4]}deg)` }}
                data-testid={`badge-${b.kind}`}
              >
                <span aria-hidden="true" className="pv-badge-ic">
                  <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.4" strokeLinecap="square">
                    {BADGE_ICON[b.kind]}
                  </svg>
                </span>
                <span className="pv-badge-t">
                  <span className="pv-badge-n">{b.name}</span>
                  <span className="mono pv-badge-d">{b.earned ? `Earned ${b.date}` : `Locked · ${b.hint}`}</span>
                </span>
              </span>
            </li>
          ))}
        </ul>
      )}
    </section>
  )
}

export type TabItem = { key: TabKey; count?: string; locked?: boolean }

/** The tab bar: arrow keys move between tabs, as a tablist should. */
export function ProfileTabBar({ tabs, active, onChange }: { tabs: TabItem[]; active: TabKey; onChange: (tab: TabKey) => void }) {
  const refs = useRef<Record<string, HTMLButtonElement | null>>({})
  const onKeyDown = (e: KeyboardEvent<HTMLDivElement>) => {
    const i = tabs.findIndex((t) => t.key === active)
    const step = e.key === 'ArrowRight' ? 1 : e.key === 'ArrowLeft' ? -1 : 0
    if (!step) return
    e.preventDefault()
    const next = tabs[(i + step + tabs.length) % tabs.length].key
    onChange(next)
    refs.current[next]?.focus()
  }
  return (
    <div role="tablist" aria-label="Profile sections" className="pv-tabs" onKeyDown={onKeyDown}>
      {tabs.map((t) => (
        <button
          key={t.key}
          ref={(el) => {
            refs.current[t.key] = el
          }}
          id={`tab-${t.key}`}
          type="button"
          role="tab"
          aria-selected={t.key === active}
          aria-controls={`panel-${t.key}`}
          tabIndex={t.key === active ? 0 : -1}
          className="pv-tab"
          onClick={() => onChange(t.key)}
        >
          {TAB_LABEL[t.key]}
          {t.count !== undefined && <span className="mono pv-tab-n">{t.count}</span>}
          {t.locked && (
            <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.8" aria-label="Has private items">
              <rect x="5" y="11" width="14" height="10" />
              <path d="M8 11V7a4 4 0 0 1 8 0v4" />
            </svg>
          )}
        </button>
      ))}
    </div>
  )
}

export function TabPanel({ tab, children }: { tab: TabKey; children: ReactNode }) {
  return (
    <div role="tabpanel" id={`panel-${tab}`} aria-labelledby={`tab-${tab}`} tabIndex={0} className="pv-panel">
      {children}
    </div>
  )
}

function Heart() {
  return (
    <svg width="14" height="14" viewBox="0 0 24 24" fill="#F16B53" stroke="#000" strokeWidth="2.4" aria-hidden="true">
      <path d="M12 20l-8-8a4.5 4.5 0 0 1 8-4 4.5 4.5 0 0 1 8 4z" />
    </svg>
  )
}

/** A build in the profile grid: Public/Private and Daily driver stickers, likes, then the card. */
export function ProfileBuild({
  build,
  names,
  own,
  pinned,
  top,
  foot,
}: {
  build: Build
  names: PartNames
  own: boolean
  pinned: boolean
  top?: ReactNode
  foot?: ReactNode
}) {
  const priv = build.visibility === 'private'
  return (
    <article aria-label={build.name} className="pv-build">
      <div className="pv-build-top">
        {top}
        {own && <span className={priv ? 'sticker pv-vis' : 'sticker pv-vis pub'}>{priv ? 'Private' : 'Public'}</span>}
        {pinned && (
          <span className="sticker" style={{ background: '#C6F079' }}>
            <PinIcon />
            Daily driver
          </span>
        )}
        <span className="mono pv-likes">
          <Heart />
          <span className="sr-only">Likes:</span>
          {priv ? '—' : (build.likeCount ?? 0)}
        </span>
      </div>
      <Link to={`/keylab/b/${build.id}`} className="pv-build-link" aria-label={`Open ${build.name}`}>
        <BuildCard build={build} names={names} keyboardWidth={300} />
      </Link>
      {foot}
    </article>
  )
}

export function EmptyPanel({ title, body, action }: { title: string; body: string; action?: ReactNode }) {
  return (
    <div className="card pv-empty">
      <h3 className="h2">{title}</h3>
      <p className="sub">{body}</p>
      {action}
    </div>
  )
}
