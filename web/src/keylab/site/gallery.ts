import type { Build } from '../api/builds.ts'

/** Featured builds in slot order, then the most liked ones not already shown, up to `size`. */
export function galleryOf(featured: Build[], popular: Build[], size: number): Build[] {
  const seen = new Set<string>()
  const out: Build[] = []
  for (const b of [...featured, ...popular]) {
    if (out.length === size) break
    if (seen.has(b.id)) continue
    seen.add(b.id)
    out.push(b)
  }
  return out
}
