import { useRef, type KeyboardEvent, type PointerEvent } from 'react'
import { clampView, maxZoom, scaleOf, type Picked, type View } from './avatarCrop.ts'

// Edit profile's Avatar card (US-25), from EditProfileDesktop: a crop area
// with a dashed square, Upload photo and Remove, Zoom, and the colour behind
// the initials. The image is cut on the server (ME-04) from the square the
// member frames here.

export const AVATAR_COLORS: Array<{ hex: string; name: string }> = [
  { hex: '#FFD24D', name: 'Sun' },
  { hex: '#C6F079', name: 'Lime' },
  { hex: '#99D6FF', name: 'Sky' },
  { hex: '#F16B53', name: 'Coral' },
  { hex: '#FFFDF5', name: 'Cream' },
]

/** The frame is the dashed square: the crop area less 20 px all round. */
export const AREA = { desktop: 220, phone: 200 }
const INSET = 20

export type Shown = { src: string; img: Picked } | null

type Props = {
  phone: boolean
  shown: Shown
  view: View
  initials: string
  color: string
  onView: (view: View) => void
  onPick: (file: File) => void
  onRemove: () => void
  onColor: (hex: string) => void
}

export default function AvatarCard({ phone, shown, view, initials, color, onView, onPick, onRemove, onColor }: Props) {
  const area = phone ? AREA.phone : AREA.desktop
  const frame = area - 2 * INSET
  const drag = useRef<{ x: number; y: number; ox: number; oy: number } | null>(null)
  const move = (next: View) => (shown ? onView(clampView(shown.img, next, frame)) : undefined)

  const s = shown ? scaleOf(shown.img, view.zoom, frame) : 1
  const top = maxZoom(shown?.img ?? { width: 400, height: 400 })

  const onPointerDown = (e: PointerEvent<HTMLDivElement>) => {
    if (!shown) return
    e.currentTarget.setPointerCapture(e.pointerId)
    drag.current = { x: e.clientX, y: e.clientY, ox: view.ox, oy: view.oy }
  }
  const onPointerMove = (e: PointerEvent<HTMLDivElement>) => {
    const d = drag.current
    if (d) move({ zoom: view.zoom, ox: d.ox + e.clientX - d.x, oy: d.oy + e.clientY - d.y })
  }
  const onKeyDown = (e: KeyboardEvent<HTMLDivElement>) => {
    const step = ({ ArrowLeft: [-8, 0], ArrowRight: [8, 0], ArrowUp: [0, -8], ArrowDown: [0, 8] } as Record<string, number[]>)[e.key]
    if (!step || !shown) return
    e.preventDefault()
    move({ zoom: view.zoom, ox: view.ox + step[0], oy: view.oy + step[1] })
  }

  const initialsSize = Math.round((phone ? 64 : 72) * (view.zoom / 100))
  return (
    <section aria-labelledby="av-h" className="card ep-card">
      <h2 id="av-h" className="h2">
        Avatar
      </h2>
      <div className="av-body">
        <div
          className="crop"
          tabIndex={0}
          role="group"
          aria-label="Crop area. Drag the image or use the arrow keys to move it."
          aria-describedby="crop-hint"
          style={{ width: area, height: area }}
          onPointerDown={onPointerDown}
          onPointerMove={onPointerMove}
          onPointerUp={() => (drag.current = null)}
          onPointerCancel={() => (drag.current = null)}
          onKeyDown={onKeyDown}
        >
          {shown ? (
            <img
              src={shown.src}
              alt=""
              draggable={false}
              className="crop-img"
              style={{
                width: shown.img.width * s,
                height: shown.img.height * s,
                transform: `translate(calc(-50% + ${view.ox}px), calc(-50% + ${view.oy}px))`,
              }}
            />
          ) : (
            <span aria-hidden="true" className="crop-initials" style={{ width: frame, height: frame, background: color, fontSize: initialsSize }}>
              {initials}
            </span>
          )}
          <span aria-hidden="true" className="crop-frame" style={{ inset: INSET }} />
        </div>
        <div className="av-controls">
          <div className="av-buttons">
            <label className="kc" style={{ cursor: 'pointer' }}>
              <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.8" strokeLinecap="square" aria-hidden="true">
                <path d="M12 15V3M7 8l5-5 5 5M4 15v6h16v-6" />
              </svg>
              Upload photo
              <input
                type="file"
                accept="image/png,image/jpeg"
                className="sr-only"
                onChange={(e) => {
                  const file = e.target.files?.[0]
                  e.target.value = ''
                  if (file) onPick(file)
                }}
              />
            </label>
            {shown && (
              <button type="button" className="kc" onClick={onRemove}>
                Remove
              </button>
            )}
          </div>
          <p id="crop-hint" className="hint">
            PNG or JPG, at least 400 × 400 px. Drag the image or use the arrow keys to frame it inside the dashed square.
          </p>
          <div className="fg">
            <label htmlFor="av-zoom" className="av-zoom-label">
              Zoom <span className="mono">{view.zoom}%</span>
            </label>
            <input
              id="av-zoom"
              type="range"
              min={100}
              max={top}
              step={5}
              value={view.zoom}
              disabled={!shown}
              onChange={(e) => move({ ...view, zoom: Number(e.target.value) })}
              className="av-zoom"
            />
          </div>
          <div className="fg">
            <span id="avc" className="av-color-label">
              Colour behind your initials
            </span>
            <div role="radiogroup" aria-labelledby="avc" className="av-swatches">
              {AVATAR_COLORS.map((c) => (
                <button
                  key={c.hex}
                  type="button"
                  role="radio"
                  className="sw"
                  aria-checked={c.hex === color}
                  aria-label={c.name}
                  onClick={() => onColor(c.hex)}
                  style={{ background: c.hex }}
                />
              ))}
            </div>
          </div>
        </div>
      </div>
    </section>
  )
}
