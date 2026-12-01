// The avatar cropper's arithmetic (US-25, EditProfileDesktop): the image sits
// behind a dashed square of FRAME px, its shorter side filling the square at
// 100 % zoom. Zoom and the drag offset decide which square of the original
// image the member keeps; that square must be at least MIN_PX of it.

export const MIN_PX = 400
export const MAX_ZOOM = 300

export type Picked = { width: number; height: number }
export type View = { zoom: number; ox: number; oy: number }

/** The most zoom that still keeps a MIN_PX square of the original. */
export function maxZoom(img: Picked): number {
  const fit = Math.floor((Math.min(img.width, img.height) / MIN_PX) * 100)
  return Math.max(100, Math.min(MAX_ZOOM, fit - (fit % 5)))
}

/** Display pixels per original pixel. */
export function scaleOf(img: Picked, zoom: number, frame: number): number {
  return (frame / Math.min(img.width, img.height)) * (zoom / 100)
}

/** Keeps the frame inside the image: the offset can move at most the overhang. */
export function clampView(img: Picked, view: View, frame: number): View {
  const zoom = Math.max(100, Math.min(maxZoom(img), view.zoom))
  const s = scaleOf(img, zoom, frame)
  const mx = Math.max(0, (img.width * s - frame) / 2)
  const my = Math.max(0, (img.height * s - frame) / 2)
  return { zoom, ox: Math.max(-mx, Math.min(mx, view.ox)), oy: Math.max(-my, Math.min(my, view.oy)) }
}

/** The square of the original image inside the frame, in whole pixels. */
export function cropOf(img: Picked, view: View, frame: number) {
  const v = clampView(img, view, frame)
  const s = scaleOf(img, v.zoom, frame)
  const size = Math.max(MIN_PX, Math.min(Math.min(img.width, img.height), Math.floor(frame / s)))
  const x = Math.round(img.width / 2 - v.ox / s - size / 2)
  const y = Math.round(img.height / 2 - v.oy / s - size / 2)
  return {
    x: Math.max(0, Math.min(img.width - size, x)),
    y: Math.max(0, Math.min(img.height - size, y)),
    size,
  }
}
