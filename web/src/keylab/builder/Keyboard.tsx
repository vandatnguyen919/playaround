import { forwardRef, memo, useCallback, useEffect, useImperativeHandle, useRef, useState } from 'react'
import { capInsets, type KeyColors, type Profile } from './keycaps.ts'
import './keyboard.css'

// The builder's keyboard preview, from Keyboard.dc.html: the 60%, 65%, 75%,
// TKL or full layout (65% unless told), flat view with the design's tilt,
// Cherry profile. Each key plays a press on pointer down and a release on
// pointer up, and the computer's own keyboard presses the matching key.
// Positions are inline styles set through the DOM (React's style prop), which
// the CSP allows; colours live in keyboard.css.

type Key = { x: number; y: number; w: number; h: number; label: string; code: string; group: 'alpha' | 'mod' | 'accent'; id: string }

/** A build's layout, as BLD-02 names it ('full' is the design's '100'). */
export type KeyboardLayout = '60' | '65' | '75' | 'tkl' | 'full'

const CODES: Record<string, string> = {
  '`': 'Backquote', '-': 'Minus', '=': 'Equal', '[': 'BracketLeft', ']': 'BracketRight', '\\': 'Backslash', ';': 'Semicolon',
  "'": 'Quote', ',': 'Comma', '.': 'Period', '/': 'Slash', Esc: 'Escape', Tab: 'Tab', Caps: 'CapsLock',
  Enter: 'Enter', Back: 'Backspace', Space: 'Space', Del: 'Delete', Ins: 'Insert', Home: 'Home', PgUp: 'PageUp', PgDn: 'PageDown',
  End: 'End', '←': 'ArrowLeft', '→': 'ArrowRight', '↑': 'ArrowUp', '↓': 'ArrowDown', Fn: 'Fn', Menu: 'ContextMenu',
  PrtSc: 'PrintScreen', ScrLk: 'ScrollLock', Pause: 'Pause',
}
const NUMPAD: Record<string, string> = {
  '/': 'NumpadDivide', '*': 'NumpadMultiply', '-': 'NumpadSubtract', '+': 'NumpadAdd', '.': 'NumpadDecimal', Enter: 'NumpadEnter', Num: 'NumLock',
}

type Board = { keys: Key[]; wide: number; high: number }

/** Keyboard.dc.html's klLayout: rows of "label|width|height", "_" for a gap. */
function board(id: KeyboardLayout): Board {
  const keys: Key[] = []
  const row = (x0: number, y: number, spec: string, numpad = false) => {
    let x = x0
    for (const token of spec.split(' ')) {
      const [label, width, height] = token.split('|')
      const w = Number(width) || 1
      const h = Number(height) || 1
      if (label === '_') {
        x += w
        continue
      }
      let code: string
      if (numpad) code = /^\d$/.test(label) ? `Numpad${label}` : NUMPAD[label] ?? label
      else if (/^[A-Z]$/.test(label)) code = `Key${label}`
      else if (/^\d$/.test(label)) code = `Digit${label}`
      else if (/^F\d+$/.test(label)) code = label
      else if (['Shift', 'Ctrl', 'Alt', 'Win'].includes(label)) {
        code = ({ Shift: 'Shift', Ctrl: 'Control', Alt: 'Alt', Win: 'Meta' } as Record<string, string>)[label] + (x < 8 ? 'Left' : 'Right')
      } else code = CODES[label] ?? label
      const group = label === 'Esc' || label === 'Enter' ? 'accent' : label.length === 1 && !'←→↑↓'.includes(label) ? 'alpha' : 'mod'
      keys.push({ x, y, w, h, label, code, group, id: `${label}@${x},${y}` })
      x += w
    }
  }
  const f = id === '60' || id === '65' ? 0 : 1.25
  const ext = id === '65' ? ['Del', 'PgUp', 'PgDn'] : id === '75' ? ['Home', 'PgUp', 'PgDn'] : null
  if (id === '75') row(0, 0, 'Esc F1 F2 F3 F4 F5 F6 F7 F8 F9 F10 F11 F12 PrtSc Ins Del')
  if (id === 'tkl' || id === 'full') row(0, 0, 'Esc _ F1 F2 F3 F4 _|.5 F5 F6 F7 F8 _|.5 F9 F10 F11 F12 _|.25 PrtSc ScrLk Pause')
  row(0, f, `${f ? '`' : 'Esc'} 1 2 3 4 5 6 7 8 9 0 - = Back|2${ext ? ` ${ext[0]}` : ''}`)
  row(0, f + 1, `Tab|1.5 Q W E R T Y U I O P [ ] \\|1.5${ext ? ` ${ext[1]}` : ''}`)
  row(0, f + 2, `Caps|1.75 A S D F G H J K L ; ' Enter|2.25${ext ? ` ${ext[2]}` : ''}`)
  row(0, f + 3, `Shift|2.25 Z X C V B N M , . / ${ext ? 'Shift|1.75 ↑ End' : 'Shift|2.75'}`)
  row(0, f + 4, `Ctrl|1.25 Win|1.25 Alt|1.25 Space|6.25 ${ext ? 'Alt Fn Ctrl ← ↓ →' : 'Alt|1.25 Win|1.25 Menu|1.25 Ctrl|1.25'}`)
  if (id === 'tkl' || id === 'full') {
    row(15.25, f, 'Ins Home PgUp')
    row(15.25, f + 1, 'Del End PgDn')
    row(16.25, f + 3, '↑')
    row(15.25, f + 4, '← ↓ →')
  }
  if (id === 'full') {
    row(18.5, f, 'Num / * -', true)
    row(18.5, f + 1, '7 8 9 +|1|2', true)
    row(18.5, f + 2, '4 5 6', true)
    row(18.5, f + 3, '1 2 3 Enter|1|2', true)
    row(18.5, f + 4, '0|2 .', true)
  }
  const wide = { '60': 15, '65': 16, '75': 16, tkl: 18.25, full: 22.5 }[id]
  return { keys, wide, high: f ? 6.25 : 5 }
}

const BOARDS = new Map<KeyboardLayout, Board>()
function boardOf(id: KeyboardLayout): Board {
  let b = BOARDS.get(id)
  if (!b) {
    b = board(id)
    BOARDS.set(id, b)
  }
  return b
}

/** Inputs that take no text: typing on the board still plays while one has focus. */
const NON_TEXT_INPUTS = new Set(['range', 'checkbox', 'radio', 'button', 'submit', 'reset', 'color'])
/** Keys those inputs use themselves. */
const CONTROL_KEYS = /^(Arrow|Page|Home$|End$|Tab$|Space$|Enter$)/

export type KeyboardHandle = {
  /** Presses a random letter key briefly, as the design does after a toggle. */
  ping: () => void
  /**
   * Presses the key with this KeyboardEvent.code, as the playground's typing
   * field does (US-14). False when the board has no such key.
   */
  press: (code: string) => boolean
  /** Lets go of the key with this code. */
  release: (code: string) => void
}

export type KeyboardProps = {
  /** Width in pixels; the height follows. */
  width: number
  onStroke: (stroke: 'press' | 'release') => void
  /** Listen to the computer's keyboard too (the page's main preview only). */
  typing?: boolean
  /** A keycap set's colours (US-06); the design's navy and mustard when left out. */
  colors?: KeyColors
  /** A keycap set's profile, which sets how much of each key the cap top covers. */
  profile?: Profile
  /** The case's face and the plate (US-07, caseParts.ts); the design's navy aluminum and brass when left out. */
  caseBg?: string
  plateBg?: string
  /** The layout to draw (US-01); 65% when left out. */
  layout?: KeyboardLayout
}

const Keyboard = forwardRef<KeyboardHandle, KeyboardProps>(function Keyboard({ width, onStroke, typing = false, colors, profile, caseBg, plateBg, layout = '65' }, ref) {
  const [pressed, setPressed] = useState<Record<string, boolean>>({})
  const { keys: KEYS, wide: UNITS_WIDE, high: UNITS_HIGH } = boardOf(layout)
  const u = width / (UNITS_WIDE + 1.1)
  const pad = u * 0.55
  const gap = Math.max(1.4, u * 0.055)
  const shadow = Math.max(1.5, u * 0.07) + (2.4 * u) / 160
  const caseH = UNITS_HIGH * u + pad * 2
  const perspective = width * 2
  const tilt = (22 * Math.PI) / 180
  const visibleH = (caseH * Math.cos(tilt) * perspective) / (perspective + caseH * Math.sin(tilt))

  // The keys held down, read synchronously so a release plays once per press.
  const held = useRef(new Set<string>())
  const down = useCallback(
    (id: string) => {
      if (held.current.has(id)) {
        return
      }
      held.current.add(id)
      setPressed((p) => ({ ...p, [id]: true }))
      onStroke('press')
    },
    [onStroke],
  )
  const up = useCallback(
    (id: string) => {
      if (!held.current.delete(id)) {
        return
      }
      setPressed((p) => {
        const next = { ...p }
        delete next[id]
        return next
      })
      onStroke('release')
    },
    [onStroke],
  )

  useImperativeHandle(ref, () => ({
    ping: () => {
      const letters = KEYS.filter((k) => /^[A-Z]$/.test(k.label))
      const key = letters[Math.floor(Math.random() * letters.length)]
      down(key.id)
      window.setTimeout(() => up(key.id), 95)
    },
    press: (code: string) => {
      const key = KEYS.find((k) => k.code === code)
      if (!key) return false
      down(key.id)
      return true
    },
    release: (code: string) => {
      const key = KEYS.find((k) => k.code === code)
      if (key) up(key.id)
    },
  }), [down, up, KEYS])

  useEffect(() => {
    if (!typing) {
      return
    }
    const target = (event: KeyboardEvent) => {
      const el = event.target as HTMLElement | null
      if (el && (el.isContentEditable || ['TEXTAREA', 'SELECT'].includes(el.tagName))) {
        return null
      }
      // A text field keeps every key. A slider, checkbox or button keeps only
      // the keys it works with, so letters still play after moving a slider.
      if (el?.tagName === 'INPUT') {
        const type = (el as HTMLInputElement).type
        if (!NON_TEXT_INPUTS.has(type) || CONTROL_KEYS.test(event.code)) {
          return null
        }
      }
      if (event.metaKey || event.ctrlKey || event.altKey) {
        return null
      }
      return KEYS.find((k) => k.code === event.code) ?? null
    }
    const onDown = (event: KeyboardEvent) => {
      const key = target(event)
      if (!key || event.repeat) {
        return
      }
      // Space and arrows would scroll the page; Tab and Enter keep their jobs.
      if (key.code === 'Space' || key.code.startsWith('Arrow')) {
        event.preventDefault()
      }
      down(key.id)
    }
    const onUp = (event: KeyboardEvent) => {
      const key = target(event)
      if (key) {
        up(key.id)
      }
    }
    window.addEventListener('keydown', onDown)
    window.addEventListener('keyup', onUp)
    return () => {
      window.removeEventListener('keydown', onDown)
      window.removeEventListener('keyup', onUp)
    }
  }, [typing, down, up, KEYS])

  const f1 = (v: number) => Math.round(v * 10) / 10
  const keys = KEYS
  const inset = capInsets(profile)
  // Colours as custom properties, read by keyboard.css.
  const palette: Record<string, string> = {}
  if (colors) {
    for (const group of ['alpha', 'mod', 'accent'] as const) {
      palette[`--kb-${group}-top`] = colors[group].top
      palette[`--kb-${group}-side`] = colors[group].side
      palette[`--kb-${group}-legend`] = colors[group].legend
    }
  }
  if (caseBg) palette['--kb-case'] = caseBg
  if (plateBg) palette['--kb-plate'] = plateBg

  return (
    <div
      className="kb"
      style={{ width, height: Math.round(visibleH + u * 0.9), ...palette }}
      data-testid="keyboard"
      data-profile={profile ?? 'cherry'}
      data-alpha={colors?.alpha.top}
      data-case={caseBg}
      data-plate={plateBg}
      data-layout={layout}
    >
      <div
        className="kb-tilt"
        style={{ top: f1(-(caseH - visibleH)), height: f1(caseH), transform: `perspective(${perspective}px) rotateX(22deg)` }}
      >
        <div className="kb-case" style={{ borderWidth: f1(Math.max(2, u * 0.085)), boxShadow: `${f1(u * 0.22)}px ${f1(u * 0.22)}px 0 #000` }} />
        <div className="kb-plate" style={{ left: f1(pad), top: f1(pad), width: f1(UNITS_WIDE * u), height: f1(UNITS_HIGH * u), borderRadius: f1(u * 0.12) }}>
          {keys.map((k) => {
            const isDown = !!pressed[k.id]
            const word = k.label.length > 1
            return (
              <button
                key={k.id}
                type="button"
                tabIndex={-1}
                aria-label={k.label === '\\' ? 'Backslash' : k.label}
                className={`kb-key ${k.group}${isDown ? ' down' : ''}`}
                style={{
                  left: f1(k.x * u),
                  top: f1(k.y * u),
                  width: f1(k.w * u - gap),
                  height: f1(k.h * u - gap),
                  borderWidth: f1(Math.max(1, u * 0.045)),
                  borderRadius: f1(0.12 * u * 0.45),
                  boxShadow: isDown ? 'none' : `${f1(shadow)}px ${f1(shadow)}px 0 #000`,
                  transform: isDown ? `translate(${f1(shadow)}px, ${f1(shadow)}px)` : 'none',
                }}
                onPointerDown={(e) => {
                  if (e.button > 0) return
                  down(k.id)
                }}
                onPointerUp={() => up(k.id)}
                onPointerLeave={() => up(k.id)}
              >
                <span
                  className="kb-top"
                  style={{
                    top: f1(inset.top * u),
                    left: f1(inset.side * u),
                    right: f1(inset.side * u),
                    bottom: f1(inset.bottom * u),
                    borderRadius: f1(0.1 * u * 0.4),
                    padding: f1(u * 0.08),
                    fontSize: f1(word ? u * 0.17 : u * 0.27),
                  }}
                >
                  {k.label === 'Space' ? '' : k.label}
                </span>
              </button>
            )
          })}
        </div>
      </div>
    </div>
  )
})

// Memoized: the page re-renders on every toggle, the keyboard need not.
export default memo(Keyboard)
