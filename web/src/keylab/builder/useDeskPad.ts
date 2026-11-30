import { useCallback, useState } from 'react'
import { loadBuild, saveBuild } from './buildState.ts'
import { PADS } from './pads.ts'

/**
 * The desk pad under the builder's preview, as an index into PADS. It is
 * kept with the build being made (US-14), so every builder page shows the
 * same pad and Save build stores it; the playground starts on it.
 */
export function useDeskPad(): [number, (index: number) => void] {
  const [pad, setPad] = useState(() => padIndex(loadBuild().deskPad))
  const pick = useCallback((index: number) => {
    setPad(index)
    saveBuild({ deskPad: PADS[index]?.id })
  }, [])
  return [pad, pick]
}

/** The PADS index of a pad id; the first pad (Sky) for none or an unknown one. */
export function padIndex(id: string | undefined): number {
  return Math.max(0, PADS.findIndex((p) => p.id === id))
}
