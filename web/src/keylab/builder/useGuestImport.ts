import { useEffect, useRef } from 'react'
import { useNavigate } from 'react-router'
import { importGuestBuilds } from '../api/builds.ts'
import { saveBuild } from './buildState.ts'
import { clearGuestBuilds, loadGuestBuilds } from './guestBuilds.ts'
import { NO_NAMES, shortSpec } from './savedBuild.ts'

/**
 * US-13: once a member is signed in, saves the builds they kept as a guest
 * (BLD-09) and clears the browser's copies, only after the API saved them.
 * The last one kept is the build on hand, so the builder now saves into it;
 * then My builds opens on it, as after Save build. A failed import keeps the
 * copies for the next visit.
 */
export function useGuestImport(signedIn: boolean): void {
  const navigate = useNavigate()
  const started = useRef(false)

  useEffect(() => {
    if (!signedIn || started.current) return
    const held = loadGuestBuilds()
    if (!held) return
    started.current = true
    importGuestBuilds(held.builds, held.key).then(
      (saved) => {
        clearGuestBuilds()
        const last = saved[saved.length - 1]
        if (!last) return
        saveBuild({ saved: { id: last.id, name: last.name, version: last.version ?? 1, spec: shortSpec(last, NO_NAMES) } })
        navigate('/keylab/builds', { state: { saved: last.id } })
      },
      () => {
        // Kept for the next visit; nothing is lost.
      },
    )
  }, [signedIn, navigate])
}
