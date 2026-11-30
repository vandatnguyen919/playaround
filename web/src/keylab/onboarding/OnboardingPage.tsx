import { useCallback, useEffect, useState } from 'react'
import { useNavigate } from 'react-router'
import { saveOnboarding } from '../api/onboarding.ts'
import { listSwitches } from '../api/switches.ts'
import { useHealth } from '../api/useHealth.ts'
import { saveBuild } from '../builder/buildState.ts'
import Keyboard from '../builder/Keyboard.tsx'
import {
  body,
  DEFAULT_LAYOUT,
  LAYOUTS,
  LEVELS,
  matchQuery,
  NO_ANSWERS,
  SOUNDS,
  STEP_NAMES,
  summary,
  waveBars,
  type Answers,
  type Step,
} from './onboarding.ts'
import { playSample } from './samplePlayer.ts'
import './onboarding.css'

// Onboarding (US-01, MktOnboarding.dc.html, MktOnboardingMobile.dc.html): three
// questions, each skippable. The answers go to ME-06 when the member finishes
// or skips, which is what makes it show once per account. The last step opens
// the builder on the chosen layout with the most popular recorded switch of
// the chosen sound.

function Wave({ seed }: { seed: number }) {
  const bars = waveBars(seed)
  return (
    <svg className="ob-wave" viewBox="0 0 480 36" preserveAspectRatio="none" aria-hidden="true">
      {bars.map((v, i) => {
        const h = Math.max(1.5, v * 16)
        return <rect key={i} x={(4 + (472 * i) / bars.length).toFixed(1)} y={(18 - h).toFixed(1)} width="6" height={(h * 2).toFixed(1)} fill={i % 2 ? '#F16B53' : '#2C2A5A'} />
      })}
    </svg>
  )
}

function PlayIcon() {
  return (
    <svg width="16" height="16" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true">
      <path d="M6 4v16l14-8z" />
    </svg>
  )
}

export default function OnboardingPage() {
  const navigate = useNavigate()
  const health = useHealth()
  const [step, setStep] = useState<Step>(1)
  const [answers, setAnswers] = useState<Answers>(NO_ANSWERS)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [narrow, setNarrow] = useState(() => typeof window !== 'undefined' && window.matchMedia('(max-width: 767px)').matches)

  useEffect(() => {
    document.title = 'Welcome · KeyLab'
    const query = window.matchMedia('(max-width: 767px)')
    const follow = () => setNarrow(query.matches)
    query.addEventListener('change', follow)
    return () => query.removeEventListener('change', follow)
  }, [])

  // Onboarding is for members; a guest goes back to the builder.
  useEffect(() => {
    if (health.state === 'ok' && !health.health.authenticated) navigate('/keylab', { replace: true })
  }, [health, navigate])

  const picked = [answers.experience, answers.soundProfile, answers.layout][step - 1]
  const sound = SOUNDS.find((s) => s.id === answers.soundProfile) ?? SOUNDS[0]
  const layout = LAYOUTS.find((l) => l.id === answers.layout) ?? LAYOUTS[1]

  function go(next: Step) {
    // Step 3 starts on 65%, as the design does.
    if (next === 3 && !answers.layout) setAnswers((a) => ({ ...a, layout: DEFAULT_LAYOUT }))
    setStep(next)
  }

  /** Sends the answers (ME-06); then the builder, or straight back for Skip for now. */
  async function finish(open: boolean) {
    if (busy) return
    setBusy(true)
    setError(null)
    try {
      await saveOnboarding(body(answers))
    } catch {
      setBusy(false)
      setError('Your answers could not be saved. Try again.')
      return
    }
    if (!open) {
      navigate('/keylab', { replace: true })
      return
    }
    let slug: string | undefined
    try {
      const matched = await listSwitches(matchQuery(answers.soundProfile))
      slug = matched.data[0]?.slug ?? (await listSwitches(matchQuery(null))).data[0]?.slug
    } catch {
      // The builder picks a switch of its own.
    }
    saveBuild({ layout: answers.layout ?? DEFAULT_LAYOUT, ...(slug ? { switch: slug } : {}) })
    navigate(slug ? `/keylab/mods?switch=${encodeURIComponent(slug)}` : '/keylab/mods', { replace: true })
  }

  const onStroke = useCallback(
    (stroke: 'press' | 'release') => {
      if (stroke === 'press') playSample(sound.sample, 1)
    },
    [sound],
  )

  const skip = (
    <button type="button" className="ob-skip" onClick={() => finish(false)} disabled={busy} data-testid="onboarding-skip">
      <span className="ob-desk">Skip for now</span>
      <span className="ob-phone">Skip</span>
    </button>
  )

  return (
    <div className="kl ob" data-testid="onboarding">
      <header className="ob-head">
        <div className="ob-head-in">
          <span className="ob-logo ob-desk">
            <span className="ob-logo-mark" aria-hidden="true">
              K
            </span>
            <span className="ob-logo-word">KEYLAB</span>
          </span>
          <span className="lbl ob-phone">Step {step} of 3</span>
          {skip}
        </div>
      </header>
      <main className="ob-main">
        <div className="ob-col">
          <div className="ob-progress-box">
            <div className="ob-progress-row ob-desk">
              <span className="lbl">Step {step} of 3</span>
              <span className="mono ob-step-name">{STEP_NAMES[step - 1].toUpperCase()}</span>
            </div>
            <ol className="ob-progress" aria-label="Progress">
              {STEP_NAMES.map((name, i) => {
                const n = i + 1
                const state = n < step ? 'done' : n === step ? 'current' : 'next'
                return (
                  <li key={name} className={`ob-bar ${state}`} aria-current={n === step ? 'step' : undefined}>
                    <span className="ob-sr">{name + (state === 'done' ? ', done' : state === 'current' ? ', current' : '')}</span>
                  </li>
                )
              })}
            </ol>
          </div>

          {step === 1 && (
            <section aria-labelledby="ob-q1" className="ob-q">
              <h1 id="ob-q1" className="ob-h1">
                HOW MUCH HAVE YOU BUILT BEFORE?
              </h1>
              <p className="ob-lead ob-desk">We’ll explain more or less as you go. You can change this later.</p>
              <div role="radiogroup" aria-labelledby="ob-q1" className="ob-levels">
                {LEVELS.map((o) => (
                  <button
                    key={o.id}
                    type="button"
                    role="radio"
                    className="ob-opt"
                    aria-checked={answers.experience === o.id}
                    onClick={() => setAnswers((a) => ({ ...a, experience: o.id }))}
                  >
                    <span className="ob-bars ob-desk" aria-hidden="true">
                      {[1, 2, 3].map((k) => (
                        <span key={k} className={k <= o.n ? 'on' : ''} style={{ height: 12 + k * 10 }} />
                      ))}
                    </span>
                    <span className="ob-opt-title">{o.title}</span>
                    <span className="ob-opt-desc">{narrow ? o.phoneDesc : o.desc}</span>
                  </button>
                ))}
              </div>
            </section>
          )}

          {step === 2 && (
            <section aria-labelledby="ob-q2" className="ob-q">
              <h1 id="ob-q2" className="ob-h1">
                WHICH SOUND DO YOU LIKE?
              </h1>
              <p className="ob-lead ob-desk">Press play on each. We’ll suggest switches and mods that land close to it.</p>
              <div role="radiogroup" aria-labelledby="ob-q2" className="ob-sounds">
                {SOUNDS.map((o) => (
                  <div key={o.id} className="ob-sound">
                    <button
                      type="button"
                      role="radio"
                      className="ob-opt"
                      aria-checked={answers.soundProfile === o.id}
                      onClick={() => {
                        setAnswers((a) => ({ ...a, soundProfile: o.id }))
                        playSample(o.sample)
                      }}
                    >
                      <span className="ob-sound-name">
                        <span className="ob-sound-title">{o.name}</span>
                        <span className="mono ob-sound-like">{o.like}</span>
                      </span>
                      <span className="ob-wave-box">
                        <Wave seed={o.seed} />
                      </span>
                    </button>
                    <button type="button" className="kc icon coral ob-play" aria-label={`Play ${o.name.toLowerCase()} sound`} onClick={() => playSample(o.sample)}>
                      <PlayIcon />
                    </button>
                  </div>
                ))}
              </div>
            </section>
          )}

          {step === 3 && (
            <section aria-labelledby="ob-q3" className="ob-q">
              <h1 id="ob-q3" className="ob-h1">
                PICK A STARTING LAYOUT.
              </h1>
              <div role="radiogroup" aria-labelledby="ob-q3" className="ob-layouts">
                {LAYOUTS.map((o) => (
                  <button
                    key={o.id}
                    type="button"
                    role="radio"
                    className={`kc ob-layout${answers.layout === o.id ? ' on' : ''}`}
                    aria-checked={answers.layout === o.id}
                    onClick={() => setAnswers((a) => ({ ...a, layout: o.id }))}
                  >
                    <span className="ob-layout-label">{o.label}</span>
                    <span className="mono ob-layout-keys">{o.keys} KEYS</span>
                  </button>
                ))}
              </div>
              <div className="ob-stage">
                <div className="ob-board">
                  <Keyboard width={narrow ? 330 : layout.width} onStroke={onStroke} layout={layout.id} />
                </div>
                <span className="mono ob-summary ob-desk" data-testid="onboarding-summary">
                  {summary(answers)}
                </span>
              </div>
            </section>
          )}

          {error && (
            <p className="ob-error" role="alert">
              {error}
            </p>
          )}

          <div className="ob-foot">
            {step > 1 ? (
              <button type="button" className="kc ob-back" onClick={() => setStep((s) => (s - 1) as Step)} aria-label="Back">
                ←<span className="ob-desk"> Back</span>
              </button>
            ) : (
              <span className="ob-desk" />
            )}
            <div className="ob-foot-go">
              {step < 3 && (
                <button
                  type="button"
                  className="kc ob-ghost"
                  onClick={() => {
                    // A skipped question is not answered, even if something was picked first.
                    setAnswers((a) => (step === 1 ? { ...a, experience: null } : { ...a, soundProfile: null }))
                    go((step + 1) as Step)
                  }}
                  data-testid="onboarding-skip-question"
                >
                  Skip question
                </button>
              )}
              {step < 3 ? (
                <button
                  type="button"
                  className="kc primary"
                  aria-disabled={!picked}
                  onClick={() => picked && go((step + 1) as Step)}
                >
                  Continue →
                </button>
              ) : (
                <button type="button" className="kc primary" aria-disabled={busy} onClick={() => finish(true)} data-testid="onboarding-open">
                  Open my build →
                </button>
              )}
            </div>
          </div>
        </div>
      </main>
    </div>
  )
}
