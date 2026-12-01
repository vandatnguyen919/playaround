import { useCallback, useEffect, useMemo, useRef, useState, type ChangeEvent, type KeyboardEvent, type ReactNode } from 'react'
import { Link, useSearchParams } from 'react-router'
import { getBuild, type Build } from '../api/builds.ts'
import { getSoundRecipe, listMods, type SoundRecipe } from '../api/parts.ts'
import { toApiProblem, type ApiProblem } from '../api/problem.ts'
import { loadBuild } from '../builder/buildState.ts'
import { caseLook } from '../builder/caseParts.ts'
import Keyboard, { type KeyboardHandle } from '../builder/Keyboard.tsx'
import { keyColors, type Profile } from '../builder/keycaps.ts'
import { PADS } from '../builder/pads.ts'
import { padIndex } from '../builder/useDeskPad.ts'
import { audio, playStroke, preload } from '../builder/recipePlayer.ts'
import { buildInput, defaultName, modNames, recipeQueryOf, switchName, type PartNames } from '../builder/savedBuild.ts'
import { usePartNames } from '../builder/usePartNames.ts'
import {
  AMBIENTS,
  charStates,
  codeFor,
  loadSettings,
  NO_TYPING,
  reverbFor,
  roomWord,
  saveSettings,
  stats,
  typeInto,
  type AmbientId,
  type Mode,
  type Settings,
  type Typing,
} from './playground.ts'
import '../pages/mods.css'
import './playground.css'

// The sound playground (US-14): PlaygroundDesktop and PlaygroundMobile, a
// frame of its own. `?build=<id>` loads a saved build through BLD-03 (public
// ones for anyone, private ones for their owner); without it the page plays
// the build being made in this browser. Keys on the board, the computer's
// keyboard and the typing field all play the build's recipe (BLD-10) at the
// page's volume and room, which this browser keeps. The desk pad starts on
// the build's own.

type Loaded =
  | { state: 'loading' }
  | { state: 'error'; problem: ApiProblem }
  | { state: 'empty' }
  | { state: 'ready'; build: Build }

/** The build on hand as a Build, so both sources look the same to the page. */
function onHand(): Promise<Build | null> {
  const state = loadBuild()
  if (!state.switch) return Promise.resolve(null)
  return listMods()
    .catch(() => [])
    .then((mods) => {
      const input = buildInput(state, mods, state.saved?.name ?? '')
      if (!input) return null
      return { ...input, id: state.saved?.id ?? 'on-hand', visibility: 'private', owner: { username: 'me' } } as unknown as Build
    })
}

function usePlaygroundBuild(id: string | null): Loaded {
  const [held, setHeld] = useState<{ key: string; loaded: Loaded }>({ key: '', loaded: { state: 'loading' } })
  const key = id ?? ''
  useEffect(() => {
    let active = true
    const pending = id ? getBuild(id) : onHand()
    pending
      .then((build) => active && setHeld({ key, loaded: build ? { state: 'ready', build } : { state: 'empty' } }))
      .catch((error: unknown) => active && setHeld({ key, loaded: { state: 'error', problem: toApiProblem(error) } }))
    return () => {
      active = false
    }
  }, [id, key])
  return held.key === key ? held.loaded : { state: 'loading' }
}

export default function PlaygroundPage() {
  const [params] = useSearchParams()
  const loaded = usePlaygroundBuild(params.get('build'))

  useEffect(() => {
    document.title = 'Sound playground · KeyLab'
  }, [])

  if (loaded.state === 'ready') {
    return <Playground build={loaded.build} />
  }
  return (
    <div className="kl pg">
      <Header label={null} mode={null} onMode={() => undefined} />
      <main className="pg-note">
        {loaded.state === 'loading' && <p className="pg-note-body">Loading build…</p>}
        {loaded.state === 'empty' && (
          <>
            <h2 className="pg-note-h">Pick a switch first</h2>
            <p className="pg-note-body">The playground plays the build you are making. Pick a switch to start.</p>
            <Link className="kc primary" to="/keylab/switches">
              Pick a switch
            </Link>
          </>
        )}
        {loaded.state === 'error' && (
          <>
            <h2 className="pg-note-h">{loaded.problem.status === 404 ? 'Build not found' : 'Something went wrong'}</h2>
            <p className="pg-note-body" role="alert">
              {loaded.problem.status === 404 ? 'This build is private, was deleted, or the link is wrong.' : loaded.problem.userMessage}
            </p>
            <Link className="kc primary" to="/keylab">
              Back to build
            </Link>
          </>
        )}
      </main>
    </div>
  )
}

function BackIcon({ size }: { size: number }) {
  return (
    <svg width={size} height={size} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="3" strokeLinecap="square" aria-hidden="true">
      <path d="M15 5l-7 7 7 7" />
    </svg>
  )
}

function Header({ label, mode, onMode, ambient }: { label: string | null; mode: Mode | null; onMode: (m: Mode) => void; ambient?: ReactNode }) {
  return (
    <header className="pg-head">
      <Link className="kc sm desk-only" to="/keylab">
        <BackIcon size={16} />
        Back to build
      </Link>
      <Link className="kc icon phone-only" to="/keylab" aria-label="Back to build">
        <BackIcon size={18} />
      </Link>
      <h1 className="pg-h1">
        <span className="desk-only">SOUND PLAYGROUND</span>
        <span className="phone-only">PLAYGROUND</span>
      </h1>
      {label && (
        <span className="mono pg-chip desk-only" data-testid="playground-build">
          {label}
        </span>
      )}
      {mode && (
        <div className="pg-controls">
          {ambient}
          <div role="radiogroup" aria-label="Mode" className="pg-modes">
            <button type="button" role="radio" className="kc sm" aria-checked={mode === 'free'} onClick={() => onMode('free')}>
              <span className="desk-only">Free type</span>
              <span className="phone-only">Free</span>
            </button>
            <button type="button" role="radio" className="kc sm" aria-checked={mode === 'test'} onClick={() => onMode('test')}>
              <span className="desk-only">Typing test</span>
              <span className="phone-only">Test</span>
            </button>
          </div>
        </div>
      )}
    </header>
  )
}

/** "NIGHT THOCK 65 · MILK YELLOW · LIGHT LUBE · CASE FOAM · BRASS". */
function buildLabel(build: Build, names: PartNames, full: boolean): string {
  const plate = build.case?.plate ? (names.caseOptions?.plates.find((p) => p.slug === build.case?.plate)?.name ?? build.case.plate) : ''
  const name = build.name || defaultName(switchName(build, names), build.layout)
  const parts = full ? [name, switchName(build, names), ...modNames(build, names), plate] : [name, switchName(build, names)]
  return parts.filter(Boolean).join(' · ').toUpperCase()
}

/** A looping noise bed under the keys, filtered per ambient; its level follows the volume. */
function useAmbient(id: AmbientId, volume: number) {
  const level = useRef<{ gain: GainNode; base: number } | null>(null)
  const volumeNow = useRef(volume)

  useEffect(() => {
    volumeNow.current = volume
    if (level.current) level.current.gain.gain.value = level.current.base * volume
  }, [volume])

  useEffect(() => {
    const ambient = AMBIENTS.find((a) => a.id === id)
    if (!ambient?.filter) return
    const ctx = audio()
    if (!ctx) return
    const length = ctx.sampleRate * 2
    const buffer = ctx.createBuffer(1, length, ctx.sampleRate)
    const data = buffer.getChannelData(0)
    let last = 0
    for (let i = 0; i < length; i++) {
      const white = Math.random() * 2 - 1
      last = (last + 0.02 * white) / 1.02
      data[i] = id === 'cafe' ? white * 0.5 : last * 3.5
    }
    const source = ctx.createBufferSource()
    source.buffer = buffer
    source.loop = true
    const filter = ctx.createBiquadFilter()
    filter.type = ambient.filter
    filter.frequency.value = ambient.hz ?? 400
    const base = ambient.gain ?? 0.05
    const gain = ctx.createGain()
    gain.gain.value = base * volumeNow.current
    source.connect(filter).connect(gain).connect(ctx.destination)
    source.start()
    level.current = { gain, base }
    return () => {
      try {
        source.stop()
      } catch {
        // Already stopped.
      }
      level.current = null
    }
  }, [id])
}

function Playground({ build }: { build: Build }) {
  const builds = useMemo(() => [build], [build])
  const names = usePartNames(builds)
  const query = useMemo(() => recipeQueryOf(build), [build])
  const [recipe, setRecipe] = useState<SoundRecipe | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [mode, setMode] = useState<Mode>('test')
  const [ambient, setAmbient] = useState<AmbientId>('off')
  const [settings, setSettings] = useState<Settings>(() => loadSettings())
  const [typing, setTyping] = useState<Typing>(NO_TYPING)
  const [pad, setPad] = useState(() => padIndex(build.deskPad))
  const [padOpen, setPadOpen] = useState(false)
  const desk = useRef<KeyboardHandle>(null)
  const phone = useRef<KeyboardHandle>(null)
  const current = useRef<SoundRecipe | null>(null)
  const listening = useRef(settings)
  /** Keys the typing field pressed on the board, released on key up. */
  const pressed = useRef(new Set<string>())

  useAmbient(ambient, settings.volume)

  useEffect(() => {
    listening.current = settings
    saveSettings(settings)
  }, [settings])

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
    const { volume, room } = listening.current
    playStroke(r, stroke, { volume, reverbMix: reverbFor(r.filters.reverbMix, room) }).then(
      () => setError(null),
      () => setError('This sound could not be played.'),
    )
  }, [])

  const board = () => (window.matchMedia('(max-width: 767px)').matches ? phone.current : desk.current)

  function keyDown(e: KeyboardEvent<HTMLInputElement>) {
    if (e.repeat) return
    const code = codeFor(e.code, e.key)
    if (board()?.press(code)) {
      pressed.current.add(code)
    } else if (e.key === 'Unidentified' || e.key === 'Process') {
      // A phone keyboard that names no key: play one anyway.
      board()?.ping()
    }
  }

  function keyUp(e: KeyboardEvent<HTMLInputElement>) {
    const code = codeFor(e.code, e.key)
    if (pressed.current.delete(code)) board()?.release(code)
  }

  function change(e: ChangeEvent<HTMLInputElement>) {
    setTyping((held) => typeInto(held, e.target.value, Date.now(), mode))
  }

  function switchMode(next: Mode) {
    setMode(next)
    setTyping(NO_TYPING)
  }

  const set = names.keycapSets.find((s) => s.slug === build.keycaps?.set)
  const look = useMemo(
    () => ({
      colors: set ? keyColors(set.colors) : undefined,
      profile: (build.keycaps?.profile ?? set?.profile) as Profile | undefined,
      ...caseLook(build.case),
      layout: build.layout,
    }),
    [set, build],
  )
  const padNow = PADS[pad]
  const s = stats(typing)
  const test = mode === 'test'
  const volumePct = `${Math.round(settings.volume * 100)}%`

  const ambientPicker = (
    <div role="radiogroup" aria-label="Ambient background" className="pg-ambient desk-only">
      <span className="lbl">Ambient</span>
      {AMBIENTS.map((a) => (
        <button key={a.id} type="button" role="radio" className="kc sm" aria-checked={a.id === ambient} onClick={() => setAmbient(a.id)}>
          {a.label}
        </button>
      ))}
    </div>
  )

  return (
    <div className={`kl pg amb-${ambient}`} data-testid="playground">
      <Header label={buildLabel(build, names, true)} mode={mode} onMode={switchMode} ambient={ambientPicker} />

      <div className="pg-ambient-row phone-only">
        <span className="lbl">Ambient</span>
        <div role="radiogroup" aria-label="Ambient background" className="pg-ambient-grid">
          {AMBIENTS.map((a) => (
            <button key={a.id} type="button" role="radio" className="kc sm" aria-checked={a.id === ambient} onClick={() => setAmbient(a.id)}>
              {a.label}
            </button>
          ))}
        </div>
      </div>

      <main className="pg-main">
        <div className="pg-board-scroll">
          <div role="group" aria-label="Keyboard on desk pad" className={`pg-pad ${padNow.className}`} data-pad={padNow.id} data-testid="desk-pad">
            <span aria-hidden="true" className="stage-stitch" />
            <div className="padctl desk-only">
              {padOpen && (
                <div className="padtray" role="radiogroup" aria-label="Desk pad">
                  {PADS.map((p, i) => (
                    <button
                      key={p.id}
                      type="button"
                      role="radio"
                      aria-checked={i === pad}
                      aria-label={p.name}
                      title={p.name}
                      className={`padsw ${p.className}`}
                      onClick={() => setPad(i)}
                    />
                  ))}
                </div>
              )}
              <button
                type="button"
                className="padtog"
                aria-expanded={padOpen}
                aria-label={`Desk pad: ${padNow.name}`}
                title={`Desk pad · ${padNow.name}`}
                onClick={() => setPadOpen(!padOpen)}
              >
                <span aria-hidden="true" className={`padtog-sw ${padNow.className}`} />
                <span className="lbl">Pad</span>
                <BackIcon size={14} />
              </button>
            </div>
            <div className="desk-only pg-board">
              <Keyboard ref={desk} width={960} onStroke={onStroke} typing {...look} />
            </div>
            <div className="phone-only pg-board">
              <Keyboard ref={phone} width={350} onStroke={onStroke} {...look} />
            </div>
          </div>
        </div>
        <div className="pg-under phone-only">
          <p className="mono pg-under-name">{buildLabel(build, names, false)}</p>
          <button
            type="button"
            className="padchip"
            onClick={() => setPad((pad + 1) % PADS.length)}
            aria-label={`Desk pad: ${padNow.name}. Tap for the next pad`}
          >
            <span aria-hidden="true" className={`padchip-sw ${padNow.className}`} />
            <span className="mono">PAD · {padNow.name.toUpperCase()}</span>
          </button>
        </div>

        {error && (
          <p className="pg-error" role="alert">
            {error}
          </p>
        )}
        {!recipe && !error && <p className="pg-error mono">Loading the sound…</p>}

        <section aria-label="Typing" className="pg-typing">
          {test && (
            <>
              <div className="pg-test">
                <p aria-label="Text to type" className="mono pg-line">
                  {charStates(typing.text).map((c, i) => (
                    <span key={i} className={`ch ${c.state}`}>
                      {c.ch}
                    </span>
                  ))}
                </p>
                <div className="pg-stats">
                  <div className="pg-stat wpm">
                    <p className="lbl">WPM</p>
                    <p className="mono" data-testid="wpm">
                      {s.wpm}
                    </p>
                  </div>
                  <div className="pg-stat acc">
                    <p className="lbl">Accuracy</p>
                    <p className="mono" data-testid="accuracy">
                      {s.accuracy}
                    </p>
                  </div>
                  <div className="pg-stat prog">
                    <p className="lbl">Progress</p>
                    <p className="mono" data-testid="progress">
                      {s.progress}
                    </p>
                  </div>
                </div>
              </div>
              {s.done && (
                <div role="status" className="pg-done">
                  <span className="desk-only">
                    DONE: {s.wpm} WPM AT {s.accuracy} ACCURACY
                  </span>
                  <span className="phone-only">
                    DONE: {s.wpm} WPM · {s.accuracy}
                  </span>
                  <button type="button" className="kc sm" onClick={() => setTyping(NO_TYPING)}>
                    <span className="desk-only">Try again</span>
                    <span className="phone-only">Again</span>
                  </button>
                </div>
              )}
            </>
          )}
          <label htmlFor="pg-input" className="lbl">
            <span className="desk-only">{test ? 'Click here and type the line above on your own keyboard' : 'Click here and type anything'}</span>
            <span className="phone-only">{test ? 'Type the line above' : 'Type anything'}</span>
          </label>
          <input
            id="pg-input"
            className="pg-field"
            type="text"
            autoComplete="off"
            autoCapitalize="off"
            spellCheck={false}
            placeholder={test ? 'Start typing…' : 'Every key plays your build'}
            value={typing.text}
            onKeyDown={keyDown}
            onKeyUp={keyUp}
            onChange={change}
          />
          <div className="pg-sliders">
            <div className="pg-slider">
              <div className="pg-slider-head">
                <label htmlFor="pg-vol" className="lbl">
                  Volume
                </label>
                <span className="mono">{volumePct}</span>
              </div>
              <input
                id="pg-vol"
                className="rng"
                type="range"
                min={0}
                max={100}
                value={Math.round(settings.volume * 100)}
                onChange={(e) => setSettings((held) => ({ ...held, volume: Number(e.target.value) / 100 }))}
              />
            </div>
            <div className="pg-slider">
              <div className="pg-slider-head">
                <label htmlFor="pg-room" className="lbl">
                  Room
                </label>
                <span className="mono">{roomWord(settings.room)}</span>
              </div>
              <input
                id="pg-room"
                className="rng"
                type="range"
                min={0}
                max={100}
                value={Math.round(settings.room * 100)}
                onChange={(e) => setSettings((held) => ({ ...held, room: Number(e.target.value) / 100 }))}
              />
            </div>
          </div>
        </section>
      </main>
    </div>
  )
}
